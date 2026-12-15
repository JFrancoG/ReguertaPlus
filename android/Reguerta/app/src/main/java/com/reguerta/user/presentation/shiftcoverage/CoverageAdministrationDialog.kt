package com.reguerta.user.presentation.shiftcoverage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.reguerta.user.R
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageAdministration
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import kotlinx.coroutines.delay

@Composable
internal fun CoverageAdministrationDialog(draft: CoverageAdministrationDraft, model: CoverageRouteViewModel) {
    val now by produceState(model.coverage.nowMillis) {
        while (true) { delay(1000); value = model.coverage.nowMillis }
    }
    Dialog(onDismissRequest = model::dismissAdministrationDraft, properties = DialogProperties(decorFitsSystemWindows = false)) {
        Surface(Modifier.safeDrawingPadding().imePadding()) {
            CoverageAdministrationForm(draft, model, now)
        }
    }
}

@Composable
private fun CoverageAdministrationForm(
    draft: CoverageAdministrationDraft,
    model: CoverageRouteViewModel,
    now: Long,
) {
    val spacing = draft.spacing
    val layoutSpacing = ReguertaThemeTokens.spacing
    val isDeparture = spacing == null && draft.permanentDeparture
    val title = when {
        spacing != null -> R.string.coverage_admin_spacing_dialog_title
        isDeparture -> R.string.coverage_admin_departure
        else -> R.string.coverage_admin_reconcile_action
    }
    val notice = when {
        spacing != null -> R.string.coverage_admin_spacing_confirmation
        isDeparture -> R.string.coverage_admin_departure_warning
        else -> R.string.coverage_admin_reconcile_confirmation
    }
    Column {
        CoverageDialogHeader(
            title = stringResource(title),
            onClose = model::dismissAdministrationDraft,
            closeTag = "coverage.admin.dismiss",
        )
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(start = layoutSpacing.xl, end = layoutSpacing.xl, bottom = layoutSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(layoutSpacing.md),
        ) {
            if (spacing != null) {
                CoverageSpacingConfirmationSummary(spacing)
            } else {
                draft.member?.let { CoverageMemberConfirmationSummary(it, isDeparture) }
            }
            Text(stringResource(notice))
            if (draft.needsReason) {
                OutlinedTextField(
                    value = draft.reason,
                    onValueChange = { draft.reason = it },
                    modifier = Modifier.fillMaxWidth().testTag("coverage.admin.reason"),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    label = { Text(stringResource(R.string.coverage_reason), style = MaterialTheme.typography.bodyMedium) },
                    minLines = if (spacing != null) 2 else 1,
                    maxLines = 3,
                )
            }
            CoverageActionButton(
                label = stringResource(if (isDeparture) R.string.coverage_admin_departure_action else R.string.coverage_confirm),
                onClick = model::confirmAdministrationDraft,
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("coverage.admin.confirm"),
                variant = if (isDeparture) ReguertaButtonVariant.DESTRUCTIVE else ReguertaButtonVariant.PRIMARY,
                enabled = model.canConfirmAdministrationDraft(now),
                fullWidth = false,
            )
        }
    }
}

@Composable
private fun CoverageMemberConfirmationSummary(
    member: ShiftCoverageAdministration.Member,
    showPendingCredits: Boolean,
) {
    Text(member.displayName, style = MaterialTheme.typography.titleMedium)
    val accountStatus = when (member.sourceActive) {
        true -> R.string.coverage_admin_account_status_active
        false -> R.string.coverage_admin_account_status_inactive
        null -> R.string.coverage_admin_account_status_unavailable
    }
    Text(stringResource(accountStatus))
    if (showPendingCredits) {
        val pendingCredits = member.credits.sumOf { it.pendingCount.toLong() }
        Text(stringResource(R.string.coverage_admin_pending_credits, pendingCredits))
    }
}

@Composable
private fun CoverageSpacingConfirmationSummary(pair: ShiftCoverageAdministration.SpacingCandidate) {
    Text(pair.displayName, style = MaterialTheme.typography.titleMedium)
    CoverageSpacingReference(
        label = stringResource(R.string.coverage_admin_spacing_previous_shift),
        value = stringResource(
            R.string.coverage_admin_spacing_shift_round,
            coverageAdministrationDate(pair.previousDate),
            pair.previousRoundNumber,
        ),
    )
    CoverageSpacingReference(
        label = stringResource(R.string.coverage_admin_spacing_proposed_shift),
        value = stringResource(
            R.string.coverage_admin_spacing_shift_round,
            coverageAdministrationDate(pair.date),
            pair.roundNumber,
        ),
    )
}

@Composable
private fun CoverageSpacingReference(label: String, value: String) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(value)
    }
}
