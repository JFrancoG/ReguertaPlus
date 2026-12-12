package com.reguerta.user.presentation.shiftcoverage

import com.reguerta.user.ui.theme.ReguertaThemeTokens
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardColors
import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reguerta.user.R
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageCommand.Action
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageFailure
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSnapshot
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSession
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun CoverageScreen(
    model: CoverageRouteViewModel,
    rehearsalNote: String? = null,
    expectedSession: ShiftCoverageSession? = null,
) {
    val currentState by model.coverage.state.collectAsStateWithLifecycle()
    val state = if (!model.isRehearsal && currentState.session != expectedSession) currentState.copy(
        snapshot = null, administration = null, pendingCommand = null, pendingAdministration = null, detailRefresh = null,
    ) else currentState
    val rehearsal = model as? CoverageRehearsalViewModel
    val caseId = model.selectedCaseId
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.session) { model.discardDraftsAfterSessionChange() }
    LaunchedEffect(model.readyPushEventId) { model.openPendingPush() }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    BackHandler(enabled = (caseId != null || state.isAdministration) && model.draft == null && model.administrationDraft == null) { model.showOverview() }
    val selected = state.snapshot?.cases?.firstOrNull { it.caseId == caseId }
    val actions = remember(state, selected, tick) { selected?.let { model.coverage.displayedActions(it) }.orEmpty() }
    val detailActionsEnabled = !state.isBusy && state.detailRefresh == null
    val showsDetailRefreshFailure = selected != null && state.detailRefresh == CoverageDetailRefresh.Failure
    val cardColors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        disabledContainerColor = MaterialTheme.colorScheme.surface,
        disabledContentColor = MaterialTheme.colorScheme.onSurface,
    )
    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    stringResource(if (state.isAdministration) R.string.coverage_admin_title else R.string.coverage_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (model.isRehearsal) {
                    Text(stringResource(R.string.coverage_rehearsal), style = MaterialTheme.typography.titleMedium)
                    Text(rehearsalNote ?: stringResource(R.string.coverage_local_note))
                } else if (expectedSession == null) Text(stringResource(R.string.coverage_personal_session_required))
            }
            state.failure?.let { failure ->
                item {
                    val message = if (state.acceptanceRejectedBySession) R.string.coverage_acceptance_rejected_sign_in else coverageFailureLabel(failure)
                    Text(stringResource(message), Modifier.testTag("coverage.failure").semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            if (state.session == null && rehearsal != null) {
                item { CoverageLogin(rehearsal) }
            } else {
                item {
                    if (caseId != null || state.isAdministration) TextButton(onClick = model::showOverview) { Text(stringResource(R.string.coverage_dismiss)) }
                    if (!state.isAdministration) {
                        Button(onClick = { model.present(Action.open) }, enabled = state.snapshot != null && model.canOpen, modifier = Modifier.testTag("coverage.open")) {
                            Text(stringResource(R.string.coverage_action_open))
                        }
                        if (caseId == null && state.snapshot?.isAdmin == true) {
                            Button(onClick = model::openAdministration, enabled = !state.isBusy && !state.hasPendingMutation,
                                modifier = Modifier.testTag("coverage.administration")) { Text(stringResource(R.string.coverage_admin_title)) }
                        }
                    }
                    TextButton(
                        onClick = model::refreshFromToolbar,
                        enabled = !state.isBusy && !showsDetailRefreshFailure && state.detailRefresh != CoverageDetailRefresh.AccessWithdrawn,
                        modifier = Modifier.testTag("coverage.refresh"),
                    ) { Text(stringResource(R.string.coverage_refresh)) }
                    if (rehearsal != null) TextButton(onClick = rehearsal::signOut, modifier = Modifier.testTag("coverage.signOut")) {
                        Text(stringResource(R.string.coverage_sign_out))
                    }
                }
                item {
                    if (state.isBusy) CircularProgressIndicator()
                    if (state.hasPendingMutation) {
                        Text(stringResource(R.string.coverage_uncertain))
                        Button(onClick = model::retryPending, enabled = !state.isBusy, modifier = Modifier.testTag("coverage.retry")) {
                            Text(stringResource(R.string.coverage_retry))
                        }
                    }
                }
                if (state.isAdministration) {
                    state.administration?.let { coverageAdministration(it, model, !state.isBusy && !state.hasPendingMutation) }
                } else if (caseId == null) {
                    item { Text(stringResource(R.string.coverage_notifications), style = MaterialTheme.typography.titleLarge) }
                    if (state.snapshot?.notifications?.isEmpty() == true) item { Text(stringResource(R.string.coverage_no_notifications)) }
                    items(state.snapshot?.notifications.orEmpty(), key = { it.eventId }) { notification ->
                        TextButton(onClick = { model.openNotification(notification.eventId) },
                            enabled = !state.isBusy && !state.hasPendingMutation,
                            modifier = Modifier.testTag("coverage.notification.${notification.eventId}")) {
                            Column {
                                Text(stringResource(R.string.coverage_notification_title))
                                Text(coverageDate(notification.sentAtMillis))
                            }
                        }
                    }
                    item { Text(stringResource(R.string.coverage_cases), style = MaterialTheme.typography.titleLarge) }
                    if (state.snapshot?.cases?.isEmpty() == true) item { Text(stringResource(R.string.coverage_empty)) }
                    items(state.snapshot?.cases.orEmpty(), key = { it.caseId }) { item ->
                        Card(onClick = { model.selectedCaseId = item.caseId }, modifier = Modifier.fillMaxWidth().testTag("coverage.case.${item.caseId}")) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(coverageKindLabel(item.type)), style = MaterialTheme.typography.titleMedium)
                                Text(coverageShiftDate(item.scheduledAtMillis))
                                Text(stringResource(R.string.coverage_absent, model.coverage.memberName(item.absentUserId)))
                                Text(stringResource(coverageStatusLabel(item.status)))
                            }
                        }
                    }
                    state.snapshot?.let { snapshot -> item { CoverageAccounting(snapshot, cardColors) } }
                } else if (selected != null) {
                    item {
                        CoverageDetail(selected, model, state.snapshot.policy.drawAvailable, Action.revealDraw in actions)
                        actions.forEach { action ->
                            Button(
                                onClick = { model.present(action, selected) },
                                enabled = detailActionsEnabled,
                                modifier = Modifier.fillMaxWidth().testTag("coverage.action.${action.name}"),
                            ) {
                                Text(stringResource(coverageActionLabel(action)))
                            }
                        }
                    }
                }
            }
        }
    }
    if (model.isRehearsal || state.session == expectedSession && expectedSession != null) {
        model.draft?.let { CoverageCommandDialog(it, model) }
        if (state.session != null) model.administrationDraft?.let { CoverageAdministrationDialog(it, model) }
        if (showsDetailRefreshFailure) {
            val dismiss = model.coverage::dismissDetailRefreshFailure
            ReguertaDialog(
                type = ReguertaDialogType.ERROR,
                title = stringResource(R.string.coverage_detail_refresh_failure_title),
                message = stringResource(R.string.coverage_read_failure_message),
                primaryAction = ReguertaDialogAction(stringResource(R.string.common_action_close), dismiss),
                dismissible = true,
                onDismissRequest = dismiss,
            )
        }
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
        Button(onClick = model::signIn, enabled = model.canSignIn, modifier = Modifier.testTag("coverage.signIn")) { Text(stringResource(R.string.coverage_sign_in)) }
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
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(coverageKindLabel(item.type)), style = MaterialTheme.typography.titleLarge)
        Text(coverageShiftDate(item.scheduledAtMillis))
        Text(stringResource(coverageStatusLabel(item.status)), Modifier.testTag("coverage.status"))
        Text(stringResource(R.string.coverage_absent, model.coverage.memberName(item.absentUserId)))
        item.acceptedUserId?.let { Text(stringResource(R.string.coverage_replacement, model.coverage.memberName(it))) }
        item.selectionPhase?.let { Text(stringResource(coveragePhaseLabel(it))) }
        if (!item.writable) Text(stringResource(R.string.coverage_read_only))
        item.offer?.takeIf { item.status == ShiftCoverageSnapshot.Status.offered }?.let {
            Text(stringResource(R.string.coverage_offered_to, model.coverage.memberName(it.userId)))
            Text("${stringResource(R.string.coverage_offer_deadline)}: ${coverageDate(it.expiresAtMillis)}")
        }
        if (item.status == ShiftCoverageSnapshot.Status.open && item.phaseClosesAtMillis != null) {
            Text("${stringResource(coveragePhaseDeadlineLabel(item.selectionPhase))}: ${coverageDate(item.phaseClosesAtMillis)}")
        } else {
            item.volunteerClosesAtMillis?.let { Text("${stringResource(R.string.coverage_volunteer_deadline)}: ${coverageDate(it)}") }
        }
        item.administration?.let { Text("${stringResource(R.string.coverage_reason)}: ${it.reason}") }
        val drawFailure = item.administration?.drawFailure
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

internal fun coveragePhaseDeadlineLabel(phase: ShiftCoverageSnapshot.Phase?): Int =
    if (phase == ShiftCoverageSnapshot.Phase.adminRequired) R.string.coverage_admin_deadline
    else R.string.coverage_phase_deadline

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
    ShiftCoverageFailure.InvalidResponse, ShiftCoverageFailure.Unavailable,
    ShiftCoverageFailure.ReadAccessWithdrawn -> R.string.coverage_unavailable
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
