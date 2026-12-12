package com.reguerta.user.presentation.shiftcoverage

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageAdministration
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import com.reguerta.user.ui.theme.disabledActionContainerColor
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal fun LazyListScope.coverageAdministration(
    snapshot: ShiftCoverageAdministration,
    model: CoverageRouteViewModel,
    enabled: Boolean,
) {
    item {
        CoverageAdministrationCard {
            Text(stringResource(R.string.coverage_admin_source_note), style = MaterialTheme.typography.bodyMedium)
            if (!snapshot.membershipWritable) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                Text(stringResource(R.string.coverage_admin_membership_closed), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    item {
        CoverageAdministrationHeading(stringResource(R.string.coverage_admin_members_title))
    }
    if (snapshot.members.isEmpty()) item {
        CoverageAdministrationCard {
            Text(stringResource(R.string.coverage_admin_no_members), style = MaterialTheme.typography.bodyMedium)
        }
    }
    items(snapshot.members, key = { "admin.member.${it.userId}" }) { member ->
        CoverageAdministrationCard(Modifier.testTag("coverage.admin.member.${member.userId}")) {
            CoverageAdministrationMemberStatus(member)
            val membershipActionsEnabled = enabled && snapshot.membershipWritable
            val disabledContainerColor = MaterialTheme.colorScheme.disabledActionContainerColor
            val actionWidth = 196.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            val centered = Modifier.align(Alignment.CenterHorizontally).widthIn(max = actionWidth)
            val actionModifier = if (membershipActionsEnabled) centered else centered.border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(percent = 50),
            )
            CoverageActionButton(
                label = stringResource(R.string.coverage_admin_apply_status_action),
                onClick = { model.presentMembership(member) },
                modifier = actionModifier.testTag("coverage.admin.reconcile.${member.userId}"),
                enabled = membershipActionsEnabled,
                disabledContainerColor = disabledContainerColor,
            )
            if (member.allowsPermanentDeparture) {
                CoverageActionButton(
                    label = stringResource(R.string.coverage_admin_departure_action),
                    onClick = { model.presentMembership(member, permanentDeparture = true) },
                    modifier = actionModifier.testTag("coverage.admin.departure.${member.userId}"),
                    variant = ReguertaButtonVariant.DESTRUCTIVE,
                    enabled = membershipActionsEnabled,
                    disabledContainerColor = disabledContainerColor,
                )
            }
        }
    }
    item {
        Column(verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.sm)) {
            CoverageAdministrationHeading(stringResource(R.string.coverage_admin_spacing_title))
            CoverageAdministrationCard {
                Text(stringResource(R.string.coverage_admin_spacing_note), style = MaterialTheme.typography.bodyMedium)
                if (snapshot.spacingCandidates.isEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    val notice = if (snapshot.spacingUnavailableReason == null) {
                        R.string.coverage_admin_no_spacing
                    } else {
                        R.string.coverage_admin_spacing_unavailable
                    }
                    Text(stringResource(notice), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    items(snapshot.spacingCandidates, key = { "admin.spacing.${it.id}" }) { pair ->
        CoverageAdministrationCard {
            CoverageAdministrationSpacingSummary(pair)
            CoverageActionButton(
                label = stringResource(R.string.coverage_admin_spacing_authorize),
                onClick = { model.presentSpacing(pair) },
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("coverage.admin.spacing.${pair.id}"),
                enabled = enabled,
                fullWidth = false,
            )
        }
    }
}

@Composable
private fun CoverageAdministrationHeading(text: String) {
    Text(text, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun CoverageAdministrationCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ReguertaThemeTokens.radius.md),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = ReguertaThemeTokens.elevation.level0),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            content = content,
        )
    }
}

@Composable
private fun CoverageAdministrationMemberStatus(member: ShiftCoverageAdministration.Member) {
    Text(member.displayName, style = MaterialTheme.typography.titleMedium)
    when {
        member.permanentDeparture -> Text(stringResource(R.string.coverage_admin_departure_recorded))
        member.sourceActive == true && member.eligible ->
            Text(stringResource(R.string.coverage_admin_member_active_eligible), style = MaterialTheme.typography.bodyMedium)
        else -> {
            Text(stringResource(when (member.sourceActive) {
                true -> R.string.coverage_admin_member_active
                false -> R.string.coverage_admin_member_inactive
                null -> R.string.coverage_admin_member_missing
            }))
            Text(stringResource(if (member.eligible) R.string.coverage_admin_member_eligible else R.string.coverage_admin_member_ineligible))
        }
    }
    if (member.pendingQueueTransition) Text(stringResource(R.string.coverage_admin_queue_pending))
    member.reserves.forEach { reserve ->
        Text(stringResource(coverageKindLabel(reserve.type)))
        Text(stringResource(if (reserve.active) R.string.coverage_reserve_active else R.string.coverage_reserve_inactive))
        if (reserve.active) Text(stringResource(R.string.coverage_admin_reserve_entered, coverageDate(reserve.enteredAtMillis)))
    }
    member.credits.forEach { credit -> CoverageAdministrationCredits(credit) }
}

@Composable
private fun CoverageAdministrationCredits(credit: ShiftCoverageAdministration.CreditSummary) {
    val locale = LocalLocale.current.platformLocale
    val integerFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val spacing = ReguertaThemeTokens.spacing
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(coverageKindLabel(credit.type)),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        CoverageAdministrationCreditCount(R.string.coverage_admin_pending_credits_label, integerFormat.format(credit.pendingCount))
        CoverageAdministrationCreditCount(R.string.coverage_admin_used_credits_label, integerFormat.format(credit.consumedCount))
        CoverageAdministrationCreditCount(R.string.coverage_admin_cancelled_credits_label, integerFormat.format(credit.cancelledCount))
    }
}

@Composable
private fun CoverageAdministrationCreditCount(@StringRes label: Int, count: String) {
    val style = MaterialTheme.typography.bodyMedium
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.sm),
    ) {
        Text(stringResource(label), modifier = Modifier.weight(1f).alignByBaseline(), style = style)
        Text(count, modifier = Modifier.alignByBaseline(), style = style)
    }
}

@Composable
internal fun CoverageAdministrationMemberSummary(member: ShiftCoverageAdministration.Member) {
    Text(member.displayName, style = MaterialTheme.typography.titleMedium)
    Text(stringResource(when (member.sourceActive) {
        true -> R.string.coverage_admin_member_active
        false -> R.string.coverage_admin_member_inactive
        null -> R.string.coverage_admin_member_missing
    }))
    Text(stringResource(if (member.eligible) R.string.coverage_admin_member_eligible else R.string.coverage_admin_member_ineligible))
    if (member.permanentDeparture) Text(stringResource(R.string.coverage_admin_departure_recorded))
    if (member.pendingQueueTransition) Text(stringResource(R.string.coverage_admin_queue_pending))
    member.reserves.forEach { reserve ->
        Text(stringResource(coverageKindLabel(reserve.type)))
        Text(stringResource(if (reserve.active) R.string.coverage_reserve_active else R.string.coverage_reserve_inactive))
        if (reserve.active) Text(stringResource(R.string.coverage_admin_reserve_entered, coverageDate(reserve.enteredAtMillis)))
    }
    member.credits.forEach { credit ->
        Text(stringResource(R.string.coverage_admin_credit_counts, stringResource(coverageKindLabel(credit.type)),
            credit.pendingCount, credit.consumedCount, credit.cancelledCount))
    }
}

@Composable
internal fun CoverageAdministrationSpacingSummary(pair: ShiftCoverageAdministration.SpacingCandidate) {
    Text(pair.displayName, style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.coverage_admin_spacing_proposal, pair.planningRequestId))
    Text(stringResource(R.string.coverage_admin_spacing_pair,
        coverageAdministrationDate(pair.previousDate), pair.previousRoundNumber,
        coverageAdministrationDate(pair.date), pair.roundNumber))
}

internal fun coverageAdministrationDate(date: String): String = LocalDate.parse(date)
    .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
