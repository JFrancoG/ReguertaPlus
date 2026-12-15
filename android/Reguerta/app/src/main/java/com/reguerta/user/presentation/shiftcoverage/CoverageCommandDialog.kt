package com.reguerta.user.presentation.shiftcoverage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reguerta.user.R
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageCommand.Action
import com.reguerta.user.ui.components.ReguertaScreenTitle
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import kotlinx.coroutines.delay

private val Action.usesCloseButton: Boolean
    get() = when (this) {
        Action.open, Action.volunteer, Action.withdrawVolunteer, Action.cancel,
        Action.offerNext, Action.offerAdmin, Action.resumeAdmin -> true
        else -> false
    }

@Composable
internal fun CoverageCommandDialog(draft: CoverageCommandDraft, model: CoverageRouteViewModel) {
    val now by produceState(model.coverage.nowMillis) {
        while (true) { delay(1000); value = model.coverage.nowMillis }
    }
    val infoNote = when (draft.action) {
        Action.accept -> R.string.coverage_accept_note
        Action.decline -> R.string.coverage_decline_note
        Action.complete -> R.string.coverage_complete_note
        Action.startSelection -> R.string.coverage_start_selection_note
        Action.commitDraw -> R.string.coverage_prepare_draw_note
        Action.revealDraw -> R.string.coverage_reveal_draw_note
        Action.expire -> R.string.coverage_expire_note
        else -> null
    }
    if (infoNote != null) {
        val state by model.coverage.state.collectAsStateWithLifecycle()
        val dismiss = { if (model.draft === draft) model.dismissDraft() }
        val isClosingOffer = draft.action == Action.expire
        val usesBackLabel = when (draft.action) {
            Action.accept, Action.decline, Action.expire, Action.commitDraw, Action.revealDraw -> true
            else -> false
        }
        val title = when (draft.action) {
            Action.expire -> R.string.coverage_offer_expired
            Action.decline -> R.string.coverage_decline_title
            else -> coverageActionLabel(draft.action)
        }
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(title),
            message = stringResource(infoNote),
            primaryAction = ReguertaDialogAction(
                label = stringResource(if (isClosingOffer) R.string.coverage_action_expire else R.string.coverage_confirm),
                onClick = { if (model.draft === draft) model.confirmDraft() },
                enabled = model.draft === draft && model.canConfirmDraft(now, state),
                modifier = Modifier.testTag("coverage.confirm"),
            ),
            secondaryAction = ReguertaDialogAction(
                label = stringResource(if (usesBackLabel) R.string.coverage_dismiss else R.string.common_action_cancel),
                onClick = dismiss,
                modifier = Modifier.testTag("coverage.dismiss"),
            ),
            equalWidthActionsAtStandardTextSize = true,
            onDismissRequest = dismiss,
        )
        return
    }

    Dialog(onDismissRequest = model::dismissDraft, properties = DialogProperties(decorFitsSystemWindows = false)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.safeDrawingPadding()) {
            if (draft.action.usesCloseButton) {
                Column {
                    CoverageDialogHeader(
                        title = stringResource(coverageActionLabel(draft.action)),
                        onClose = model::dismissDraft,
                        closeTag = "coverage.dismiss",
                    )
                    CoverageCommandForm(draft, model, now, Modifier.weight(1f, fill = false))
                }
            } else {
                CoverageCommandForm(draft, model, now)
            }
        }
    }
}

@Composable
internal fun CoverageDialogHeader(title: String, onClose: () -> Unit, closeTag: String) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 8.dp, end = 8.dp)) {
        ReguertaScreenTitle(title = title, modifier = Modifier.weight(1f).padding(top = 8.dp))
        IconButton(onClick = onClose, modifier = Modifier.testTag(closeTag)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_action_close))
        }
    }
}

@Composable
private fun CoverageCommandForm(
    draft: CoverageCommandDraft,
    model: CoverageRouteViewModel,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val isReportingAbsence = draft.action == Action.open
    val isContinuingSelection = draft.action == Action.offerNext
    val isOfferingCoverage = draft.action == Action.offerAdmin
    val isReopeningRequest = draft.action == Action.resumeAdmin
    val usesCompactReason = isOfferingCoverage || isReopeningRequest
    val usesCompactConfirm = isContinuingSelection || usesCompactReason
    val usesCloseButton = draft.action.usesCloseButton
    val note = when (draft.action) {
        Action.volunteer -> R.string.coverage_volunteer_note
        Action.withdrawVolunteer -> R.string.coverage_withdraw_volunteer_note
        Action.cancel -> R.string.coverage_cancel_note
        Action.offerAdmin -> R.string.coverage_offer_admin_note
        Action.resumeAdmin -> R.string.coverage_resume_admin_note
        else -> R.string.coverage_confirm_note
    }
    val confirmationLabel = if (draft.action == Action.cancel) {
        R.string.coverage_confirm_cancellation
    } else {
        R.string.coverage_confirm
    }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(
            start = 20.dp,
            top = if (usesCloseButton) 0.dp else 20.dp,
            end = 20.dp,
            bottom = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!usesCloseButton) ReguertaScreenTitle(stringResource(coverageActionLabel(draft.action)))
        Text(stringResource(note))
        if (isReportingAbsence) {
            Text(stringResource(R.string.coverage_shift))
            draft.shifts.forEach { shift ->
                TextButton(onClick = { draft.shiftId = shift.shiftId; draft.memberId = "" }) {
                    RadioButton(selected = draft.shiftId == shift.shiftId, onClick = null)
                    Text("${stringResource(coverageKindLabel(shift.type))} · ${coverageShiftDate(shift.scheduledAtMillis)}")
                }
            }
        }
        if (isOfferingCoverage) {
            CoverageOfferMemberPicker(draft)
        } else if (draft.needsMember) {
            Text(stringResource(R.string.coverage_member))
            draft.members.forEach { member ->
                TextButton(onClick = { draft.memberId = member.memberId }, modifier = Modifier.testTag("coverage.member.${member.memberId}")) {
                    RadioButton(selected = draft.memberId == member.memberId, onClick = null)
                    Text(member.displayName)
                }
            }
        }
        if (draft.needsReason) {
            OutlinedTextField(
                value = draft.reason,
                onValueChange = { draft.reason = it },
                label = { Text(stringResource(R.string.coverage_reason)) },
                modifier = Modifier.fillMaxWidth().testTag("coverage.reason"),
                textStyle = if (usesCompactReason) MaterialTheme.typography.bodyMedium else LocalTextStyle.current,
                minLines = if (usesCompactReason) 2 else 1,
                maxLines = if (usesCompactReason) 3 else Int.MAX_VALUE,
            )
        }
        if (draft.needsDeadline) {
            val expiryMillis = draft.offerExpiresAtMillis?.takeIf { !isOfferingCoverage || it > now }
            val showDeadlineError = isOfferingCoverage && draft.deadlineMinutes.isNotEmpty() && expiryMillis == null
            val minutesLabel = stringResource(R.string.coverage_minutes)
            Column(verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs)) {
                if (isOfferingCoverage) {
                    Text(
                        text = minutesLabel,
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = draft.deadlineMinutes,
                    onValueChange = { draft.deadlineMinutes = it },
                    label = if (isOfferingCoverage) null else ({ Text(minutesLabel) }),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = if (isOfferingCoverage) {
                        Modifier.fillMaxWidth().semantics { contentDescription = minutesLabel }
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    singleLine = true,
                    isError = showDeadlineError,
                    supportingText = if (showDeadlineError) {
                        { Text(stringResource(R.string.coverage_offer_deadline_invalid)) }
                    } else {
                        null
                    },
                )
            }
            expiryMillis?.let {
                val expiry = stringResource(R.string.coverage_offer_deadline_format, coverageDate(it))
                if (isContinuingSelection || isOfferingCoverage) {
                    CoverageOfferExpiry(expiry)
                } else {
                    Text(expiry)
                }
                if (!isOfferingCoverage) Text(stringResource(R.string.coverage_deadline_bounded))
            }
        }
        val confirmModifier = when {
            isOfferingCoverage -> Modifier.align(Alignment.CenterHorizontally).widthIn(
                max = 196.dp * LocalDensity.current.fontScale.coerceAtLeast(1f),
            )
            usesCompactConfirm -> Modifier.align(Alignment.CenterHorizontally)
            else -> Modifier
        }
        val canConfirm = if (isReopeningRequest) {
            val state by model.coverage.state.collectAsStateWithLifecycle()
            model.draft === draft && model.canConfirmDraft(now, state)
        } else {
            model.canConfirmDraft(now)
        }
        CoverageActionButton(
            label = stringResource(confirmationLabel),
            onClick = { if (!isReopeningRequest || model.draft === draft) model.confirmDraft() },
            modifier = confirmModifier.testTag("coverage.confirm"),
            variant = if (draft.action.isDestructiveCoverageAction()) {
                ReguertaButtonVariant.DESTRUCTIVE
            } else {
                ReguertaButtonVariant.PRIMARY
            },
            enabled = canConfirm,
            fullWidth = isOfferingCoverage || !usesCompactConfirm,
        )
        if (!usesCloseButton) {
            CoverageActionButton(
                label = stringResource(R.string.coverage_dismiss),
                onClick = model::dismissDraft,
                modifier = Modifier.testTag("coverage.dismiss"),
                variant = ReguertaButtonVariant.TEXT,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoverageOfferMemberPicker(draft: CoverageCommandDraft) {
    val members = draft.members
    var expanded by remember(draft) { mutableStateOf(false) }
    val selection = members.firstOrNull { it.memberId == draft.memberId }
    val fallback = if (members.isEmpty()) R.string.coverage_no_offer_members else R.string.coverage_choose_offer_member
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selection?.displayName ?: stringResource(fallback),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(
                ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                enabled = members.isNotEmpty(),
            ).testTag("coverage.memberPicker"),
            label = { Text(stringResource(R.string.coverage_member)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            textStyle = MaterialTheme.typography.bodyMedium,
            readOnly = true,
            enabled = members.isNotEmpty(),
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            members.forEach { member ->
                DropdownMenuItem(
                    text = { Text(member.displayName) },
                    modifier = Modifier.testTag("coverage.member.${member.memberId}"),
                    onClick = {
                        draft.memberId = member.memberId
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CoverageOfferExpiry(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ReguertaThemeTokens.radius.sm),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(ReguertaThemeTokens.spacing.md),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
