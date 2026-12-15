package com.reguerta.user.presentation.settings

import com.reguerta.user.presentation.shifts.effectiveDateMillis
import com.reguerta.user.presentation.shifts.toLocalizedDateTime
import com.reguerta.user.presentation.shifts.toWeekKey
import androidx.annotation.StringRes
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.byValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.isProducer
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryCalendarZoneId
import com.reguerta.user.domain.products.EcoBasketPricingWeek
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftPlanningCandidate
import com.reguerta.user.domain.shifts.ShiftPlanningMode
import com.reguerta.user.domain.shifts.ShiftPlanningRequestObservation
import com.reguerta.user.domain.shifts.ShiftPlanningRequestStatus
import com.reguerta.user.domain.shifts.ShiftPlanningRequestType
import com.reguerta.user.domain.shifts.ShiftType
import com.reguerta.user.ui.components.ReguertaFeedbackCard
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaFlatButton
import com.reguerta.user.ui.theme.AppAppearance
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import java.util.Locale

@Composable
internal fun SettingsRoute(
    appAppearance: AppAppearance,
    currentMember: Member?,
    authenticatedMember: Member?,
    members: List<Member>,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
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
    isUpdatingProducerCatalogVisibility: Boolean,
    isDevelopImpersonationEnabled: Boolean,
    nowOverrideMillis: Long?,
    onImpersonateMember: (String) -> Unit,
    onClearImpersonation: () -> Unit,
    onSetNowOverrideMillis: (Long?) -> Unit,
    onShiftNowByDays: (Int) -> Unit,
    onAppAppearanceChanged: (AppAppearance) -> Unit,
    onSetProducerCatalogVisibility: (Boolean, onFailure: () -> Boolean, onSuccess: () -> Unit) -> Unit,
    onRefreshDeliveryCalendar: ((Long) -> Boolean) -> Unit,
    allowCalendarReadFailureDialog: Boolean = true,
    onSaveDeliveryCalendarOverride: (String, DeliveryWeekday, String, onSuccess: () -> Unit) -> Unit,
    onSubmitShiftPlanningRequest: (Int, Int, onSuccess: () -> Unit) -> Unit,
    onStageShiftPlanningPreview: (onSuccess: () -> Unit) -> Unit,
    sessionEpoch: Long = 0L,
    onLoadEcoBasketPricingWeeks: (suspend () -> List<EcoBasketPricingWeek>)? = null,
    onScheduleEcoBasketPrice: (suspend (String, Long) -> List<EcoBasketPricingWeek>)? = null,
) {
    var isImpersonationExpanded by rememberSaveable { mutableStateOf(false) }
    var activeAdminModal by rememberSaveable(currentMember?.id, currentMember?.isAdmin, authenticatedMember?.id, sessionEpoch) {
        mutableStateOf<SettingsAdminModal?>(null)
    }
    val catalogVisibilityVisit = if (currentMember?.isProducer == true) {
        remember(currentMember.id, authenticatedMember?.id, sessionEpoch) {
            SettingsVisitNotice<ProducerCatalogVisibilityNotice>()
        }
    } else {
        null
    }
    val catalogVisibilityNotice = catalogVisibilityVisit?.notice?.takeIf {
        it.catalogEnabled == currentMember?.producerCatalogEnabled
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSectionTitle(stringResource(R.string.settings_scope_general))
        AppearanceSelector(
            selectedAppearance = appAppearance,
            onAppearanceSelected = onAppAppearanceChanged,
        )

        if (catalogVisibilityVisit != null && currentMember != null) {
            DisposableEffect(catalogVisibilityVisit) {
                catalogVisibilityVisit.isActive = true
                onDispose { catalogVisibilityVisit.isActive = false }
            }
            val catalogEnabled = currentMember.producerCatalogEnabled
            LaunchedEffect(catalogVisibilityVisit, catalogEnabled) {
                if (catalogVisibilityVisit.notice?.catalogEnabled != catalogEnabled) catalogVisibilityVisit.notice = null
            }
            HorizontalDivider()
            SettingsSectionTitle(stringResource(R.string.settings_scope_producer))
            ProducerVacationModeSetting(
                isVacationModeEnabled = !catalogEnabled,
                isSaving = isUpdatingProducerCatalogVisibility,
                onVacationModeChanged = { vacationEnabled ->
                    onSetProducerCatalogVisibility(
                        !vacationEnabled,
                        {
                            catalogVisibilityVisit.show(
                                if (vacationEnabled) ProducerCatalogVisibilityNotice.PAUSE_FAILED
                                else ProducerCatalogVisibilityNotice.REACTIVATION_FAILED,
                            )
                        },
                    ) {
                        catalogVisibilityVisit.show(
                            if (vacationEnabled) {
                                ProducerCatalogVisibilityNotice.PAUSED
                            } else {
                                ProducerCatalogVisibilityNotice.REACTIVATED
                            },
                        )
                    }
                },
            )
            catalogVisibilityNotice?.takeIf { activeAdminModal == null }?.let { notice ->
                ReguertaDialog(
                    type = notice.dialogType,
                    title = stringResource(notice.titleRes),
                    message = stringResource(notice.messageRes),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { catalogVisibilityVisit.notice = null },
                    ),
                )
            }
        }

        if (currentMember?.isAdmin == true) {
            val calendarReadVisit = remember(currentMember.id, authenticatedMember?.id, sessionEpoch) {
                SettingsVisitNotice<Long>()
            }
            DisposableEffect(calendarReadVisit) {
                calendarReadVisit.isActive = true
                onRefreshDeliveryCalendar(calendarReadVisit::show)
                onDispose { calendarReadVisit.isActive = false }
            }
            LaunchedEffect(calendarReadVisit, deliveryCalendarReadRevision) {
                calendarReadVisit.notice?.takeIf { it < deliveryCalendarReadRevision }?.let {
                    calendarReadVisit.notice = null
                }
            }
            HorizontalDivider()
            SettingsSectionTitle(stringResource(R.string.settings_scope_admin))
            if (authenticatedMember?.id == currentMember.id && authenticatedMember.isAdmin &&
                onLoadEcoBasketPricingWeeks != null && onScheduleEcoBasketPrice != null
            ) {
                androidx.compose.runtime.key(sessionEpoch) {
                    AdminEcoBasketPriceSection(
                        isSheetVisible = activeAdminModal == SettingsAdminModal.ECO_BASKET_PRICE,
                        onOpenSheet = { activeAdminModal = SettingsAdminModal.ECO_BASKET_PRICE },
                        onDismissSheet = {
                            if (activeAdminModal == SettingsAdminModal.ECO_BASKET_PRICE) activeAdminModal = null
                        },
                        onLoadWeeks = onLoadEcoBasketPricingWeeks,
                        onSchedule = onScheduleEcoBasketPrice,
                    )
                }
                HorizontalDivider()
            }
            AdminDeliveryCalendarSection(
                currentMember = currentMember,
                shifts = shifts,
                overrides = deliveryCalendarOverrides,
                defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
                nowMillis = nowOverrideMillis ?: System.currentTimeMillis(),
                isLoading = isLoadingDeliveryCalendar,
                isSaving = isSavingDeliveryCalendar,
                isPickerVisible = activeAdminModal == SettingsAdminModal.DELIVERY_CALENDAR,
                onOpenPicker = { activeAdminModal = SettingsAdminModal.DELIVERY_CALENDAR },
                onDismissPicker = {
                    if (activeAdminModal == SettingsAdminModal.DELIVERY_CALENDAR) activeAdminModal = null
                },
                onSaveOverride = onSaveDeliveryCalendarOverride,
            )
            HorizontalDivider()
            AdminShiftPlanningSection(
                currentMemberId = currentMember.id,
                members = members,
                isSubmitting = isSubmittingShiftPlanningRequest,
                activePreviewRequestId = activeShiftPlanningPreviewRequestId,
                observation = shiftPlanningObservation,
                candidate = shiftPlanningCandidate,
                isLoadingCandidate = isLoadingShiftPlanningCandidate,
                isRefreshingAfterActivation = isRefreshingShiftsAfterActivation,
                updatedShiftBoardActivationRequestId = updatedShiftBoardActivationRequestId,
                activeModal = activeAdminModal,
                onModalChange = { activeAdminModal = it },
                onCloseModal = { if (activeAdminModal == it) activeAdminModal = null },
                onSubmit = onSubmitShiftPlanningRequest,
                onStage = onStageShiftPlanningPreview,
            )
            if (allowCalendarReadFailureDialog && calendarReadVisit.notice == deliveryCalendarReadRevision &&
                !isLoadingDeliveryCalendar &&
                activeAdminModal == null && catalogVisibilityNotice == null
            ) {
                ReguertaDialog(
                    type = ReguertaDialogType.ERROR,
                    title = stringResource(R.string.feedback_load_error_title),
                    message = stringResource(R.string.feedback_unable_load_data),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { calendarReadVisit.notice = null },
                    ),
                )
            }
        }

        if (isDevelopImpersonationEnabled && currentMember != null && authenticatedMember != null) {
            HorizontalDivider()
            SettingsSectionTitle(stringResource(R.string.settings_scope_develop))
            Text(
                text = stringResource(R.string.settings_develop_impersonation_summary),
                style = MaterialTheme.typography.bodyMedium,
            )
            val isImpersonating = currentMember.id != authenticatedMember.id
            Text(
                text = stringResource(
                    R.string.settings_develop_real_account_format,
                    authenticatedMember.displayName,
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (isImpersonating) {
                    stringResource(R.string.settings_develop_viewing_as_format, currentMember.displayName)
                } else {
                    stringResource(R.string.settings_develop_using_own_profile)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (isImpersonating) {
                ReguertaFlatButton(
                    label = stringResource(R.string.settings_develop_back_to_real_profile),
                    onClick = onClearImpersonation,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            HorizontalDivider()
            Text(
                text = stringResource(R.string.settings_develop_impersonation_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            ReguertaFlatButton(
                label = if (isImpersonationExpanded) {
                    stringResource(R.string.settings_develop_hide_members)
                } else {
                    stringResource(R.string.settings_develop_choose_member)
                },
                onClick = { isImpersonationExpanded = !isImpersonationExpanded },
                modifier = Modifier.fillMaxWidth(),
            )
            if (isImpersonationExpanded) {
                members
                    .filter { it.isActive }
                    .sortedBy { it.displayName.lowercase(Locale.getDefault()) }
                    .forEach { member ->
                        val isSelected = member.id == currentMember.id
                        ReguertaFlatButton(
                            label = member.displayName,
                            onClick = {
                                onImpersonateMember(member.id)
                                isImpersonationExpanded = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isSelected,
                        )
                    }
            }
            HorizontalDivider()
            Text(
                text = stringResource(R.string.settings_develop_clock_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = nowOverrideMillis?.let {
                    stringResource(R.string.settings_develop_simulated_date_format, it.toLocalizedDateTime())
                } ?: stringResource(R.string.settings_develop_simulated_date_disabled),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReguertaFlatButton(
                    label = stringResource(R.string.settings_develop_previous_day),
                    onClick = { onShiftNowByDays(-1) },
                    modifier = Modifier.weight(1f),
                )
                ReguertaFlatButton(
                    label = stringResource(R.string.settings_develop_next_day),
                    onClick = { onShiftNowByDays(1) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReguertaFlatButton(
                    label = stringResource(R.string.settings_develop_now),
                    onClick = { onSetNowOverrideMillis(System.currentTimeMillis()) },
                    modifier = Modifier.weight(1f),
                )
                ReguertaFlatButton(
                    label = stringResource(R.string.settings_develop_reset),
                    onClick = { onSetNowOverrideMillis(null) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private class SettingsVisitNotice<T> {
    var isActive = false
    var notice by mutableStateOf<T?>(null)

    fun show(notice: T): Boolean {
        if (!isActive) return false
        this.notice = notice
        return true
    }
}

private enum class SettingsAdminModal { ECO_BASKET_PRICE, DELIVERY_CALENDAR, PLANNING_PREVIEW, PLANNING_STAGE }

private enum class ProducerCatalogVisibilityNotice(
    val catalogEnabled: Boolean,
    @param:StringRes val titleRes: Int,
    @param:StringRes val messageRes: Int,
    val dialogType: ReguertaDialogType,
) {
    PAUSED(false, R.string.settings_catalog_paused_title, R.string.settings_catalog_paused_message, ReguertaDialogType.INFO),
    REACTIVATED(true, R.string.settings_catalog_enabled_title, R.string.settings_catalog_enabled_message, ReguertaDialogType.INFO),
    PAUSE_FAILED(
        true,
        R.string.settings_catalog_visibility_error_title,
        R.string.settings_catalog_pause_error_message,
        ReguertaDialogType.ERROR,
    ),
    REACTIVATION_FAILED(
        false,
        R.string.settings_catalog_visibility_error_title,
        R.string.settings_catalog_reactivation_error_message,
        ReguertaDialogType.ERROR,
    ),
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun AppearanceSelector(
    selectedAppearance: AppAppearance,
    onAppearanceSelected: (AppAppearance) -> Unit,
) {
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_appearance_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = stringResource(R.string.settings_appearance_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppAppearance.entries.forEach { appearance ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = selectedAppearance == appearance,
                        onClick = { onAppearanceSelected(appearance) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RadioButton(
                    selected = selectedAppearance == appearance,
                    onClick = null,
                )
                Text(
                    text = stringResource(appearance.labelResource),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ProducerVacationModeSetting(
    isVacationModeEnabled: Boolean,
    isSaving: Boolean,
    onVacationModeChanged: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = isVacationModeEnabled,
                enabled = !isSaving,
                role = Role.Switch,
                onValueChange = onVacationModeChanged,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_vacation_mode_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(R.string.settings_vacation_mode_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = isVacationModeEnabled,
            onCheckedChange = null,
            enabled = !isSaving,
        )
    }
}

private val AppAppearance.labelResource: Int
    get() = when (this) {
        AppAppearance.SYSTEM -> R.string.settings_appearance_system
        AppAppearance.LIGHT -> R.string.settings_appearance_light
        AppAppearance.DARK -> R.string.settings_appearance_dark
    }

@Composable
private fun AdminDeliveryCalendarSection(
    currentMember: Member,
    shifts: List<ShiftAssignment>,
    overrides: List<DeliveryCalendarOverride>,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    nowMillis: Long,
    isLoading: Boolean,
    isSaving: Boolean,
    isPickerVisible: Boolean,
    onOpenPicker: () -> Unit,
    onDismissPicker: () -> Unit,
    onSaveOverride: (String, DeliveryWeekday, String, onSuccess: () -> Unit) -> Unit,
) {
    val futureWeeks = remember(shifts, overrides, nowMillis) {
        shifts.filter {
            it.type == ShiftType.DELIVERY && it.effectiveDateMillis(overrides, DeliveryCalendarZoneId) > nowMillis
        }
            .sortedBy { it.effectiveDateMillis(overrides, DeliveryCalendarZoneId) }
            .distinctBy { it.dateMillis.toWeekKey(DeliveryCalendarZoneId) }
    }
    LaunchedEffect(isPickerVisible, futureWeeks.isEmpty(), isLoading) {
        if (isPickerVisible && futureWeeks.isEmpty() && !isLoading) onDismissPicker()
    }
    Text(
        text = stringResource(R.string.settings_delivery_calendar_title),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
    )
    if (isLoading) {
        Text(
            text = stringResource(R.string.settings_delivery_calendar_loading),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else if (futureWeeks.isEmpty()) {
        Text(
            text = stringResource(R.string.settings_delivery_calendar_empty),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        Text(
            text = stringResource(R.string.settings_delivery_calendar_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            ReguertaButton(
                label = stringResource(R.string.settings_delivery_calendar_action_change_day),
                onClick = onOpenPicker,
                fullWidth = false,
            )
        }
    }
    if (isPickerVisible && futureWeeks.isNotEmpty()) {
        DeliveryCalendarWeekPickerDialog(
            currentMember = currentMember,
            futureWeeks = futureWeeks,
            overrides = overrides,
            defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek ?: DeliveryWeekday.WEDNESDAY,
            nowMillis = nowMillis,
            isSaving = isSaving,
            isLoading = isLoading,
            onDismiss = onDismissPicker,
            onSaveOverride = onSaveOverride,
        )
    }
}

@Composable
private fun ColumnScope.AdminShiftPlanningSection(
    currentMemberId: String,
    members: List<Member>,
    isSubmitting: Boolean,
    activePreviewRequestId: String?,
    observation: ShiftPlanningRequestObservation?,
    candidate: ShiftPlanningCandidate?,
    isLoadingCandidate: Boolean,
    isRefreshingAfterActivation: Boolean,
    updatedShiftBoardActivationRequestId: String?,
    activeModal: SettingsAdminModal?,
    onModalChange: (SettingsAdminModal) -> Unit,
    onCloseModal: (SettingsAdminModal) -> Unit,
    onSubmit: (Int, Int, onSuccess: () -> Unit) -> Unit,
    onStage: (onSuccess: () -> Unit) -> Unit,
) {
    val deliverySeasonInput = rememberTextFieldState()
    val marketSeasonInput = rememberTextFieldState()
    val isConfirmingPreview = activeModal == SettingsAdminModal.PLANNING_PREVIEW
    val isConfirmingStage = activeModal == SettingsAdminModal.PLANNING_STAGE
    val deliverySeason = deliverySeasonInput.text.toString().toIntOrNull()?.takeIf { it in 2000..9998 }
    val marketSeason = marketSeasonInput.text.toString().toIntOrNull()?.takeIf { it in 2000..9998 }
    val observedPreview = observation?.takeIf {
        it.requestedByUserId == currentMemberId && it.isPreviewInProgress
    }
    val previewStatus = if (activePreviewRequestId != null) {
        observedPreview?.takeIf { it.id == activePreviewRequestId }?.status ?: ShiftPlanningRequestStatus.REQUESTED
    } else {
        observedPreview?.status
    }
    val isPreviewInProgress = previewStatus != null
    val blocksPlanningActions = isPreviewInProgress || isRefreshingAfterActivation
    val canSubmit = !isSubmitting && !blocksPlanningActions
    val canPreview = canSubmit && deliverySeason != null && marketSeason != null
    val spacing = ReguertaThemeTokens.spacing

    LaunchedEffect(blocksPlanningActions) {
        if (blocksPlanningActions && isConfirmingPreview) onCloseModal(SettingsAdminModal.PLANNING_PREVIEW)
        if (blocksPlanningActions && isConfirmingStage) onCloseModal(SettingsAdminModal.PLANNING_STAGE)
    }

    Text(
        text = stringResource(R.string.settings_shift_planning_title),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = stringResource(R.string.settings_shift_planning_subtitle),
        style = MaterialTheme.typography.bodyMedium,
    )
    PlanningSeasonField(
        state = deliverySeasonInput,
        label = stringResource(R.string.settings_shift_planning_delivery_season),
    )
    PlanningSeasonField(
        state = marketSeasonInput,
        label = stringResource(R.string.settings_shift_planning_market_season),
    )
    ReguertaButton(
        label = stringResource(R.string.settings_shift_planning_action_preview),
        onClick = { if (canPreview) onModalChange(SettingsAdminModal.PLANNING_PREVIEW) },
        modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
        textStyle = MaterialTheme.typography.titleMedium,
        horizontalPadding = spacing.lg,
        verticalPadding = spacing.sm,
        enabled = canPreview,
        fullWidth = false,
    )
    if (isSubmitting) {
        Text(
            text = stringResource(R.string.settings_shift_planning_submitting),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (isRefreshingAfterActivation) {
        ReguertaFeedbackCard(
            title = stringResource(R.string.settings_shift_planning_syncing_title),
            message = stringResource(R.string.settings_shift_planning_syncing_message),
        )
    } else if (previewStatus != null) {
        ReguertaFeedbackCard(
            title = stringResource(R.string.settings_shift_planning_preview_in_progress_title),
            message = stringResource(
                if (previewStatus == ShiftPlanningRequestStatus.PROCESSING) {
                    R.string.settings_shift_planning_preview_processing
                } else {
                    R.string.settings_shift_planning_preview_queued
                },
            ),
        )
    }
    observation.takeIf { !isPreviewInProgress || isRefreshingAfterActivation }?.let { request ->
        if (!isRefreshingAfterActivation) {
            ShiftPlanningObservationStatus(
                request = request,
                isBoardUpdated = request.id == updatedShiftBoardActivationRequestId,
            )
        }
        request.completedSummary?.let { summary ->
            val deliveryShiftCount = summary.delivery.generatedShiftCount
            val marketShiftCount = summary.market.generatedShiftCount
            Text(
                text = stringResource(
                    R.string.settings_shift_planning_summary_format,
                    planningShiftCountLabel(deliveryShiftCount),
                    planningShiftCountLabel(marketShiftCount),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (
            !blocksPlanningActions &&
            request.mode == ShiftPlanningMode.PREVIEW &&
            request.status == ShiftPlanningRequestStatus.COMPLETED &&
            request.requestedByUserId == currentMemberId &&
            request.completedSummary != null
        ) {
            ReguertaButton(
                label = stringResource(R.string.settings_shift_planning_action_stage),
                onClick = { if (canSubmit) onModalChange(SettingsAdminModal.PLANNING_STAGE) },
                modifier = Modifier.fillMaxWidth(),
                enabled = canSubmit,
            )
        }
    }
    if (!isPreviewInProgress || isRefreshingAfterActivation) {
        if (isLoadingCandidate) {
            Text(
                text = stringResource(R.string.settings_shift_planning_candidate_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        candidate?.let { stagedCandidate ->
            PreparedShiftProposal(stagedCandidate, members)
        }
    }

    if (isConfirmingPreview && !blocksPlanningActions && deliverySeason != null && marketSeason != null) {
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(R.string.settings_shift_planning_alert_title_preview),
            message = stringResource(R.string.settings_shift_planning_alert_message),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_confirm),
                enabled = canPreview,
                onClick = {
                    if (canPreview) {
                        onSubmit(deliverySeason, marketSeason) {
                            onCloseModal(SettingsAdminModal.PLANNING_PREVIEW)
                        }
                    }
                },
            ),
            secondaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_cancel),
                onClick = { onCloseModal(SettingsAdminModal.PLANNING_PREVIEW) },
            ),
            equalWidthActionsAtStandardTextSize = true,
            onDismissRequest = { onCloseModal(SettingsAdminModal.PLANNING_PREVIEW) },
        )
    }
    if (isConfirmingStage && !blocksPlanningActions) {
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(R.string.settings_shift_planning_alert_title_stage),
            message = stringResource(R.string.settings_shift_planning_alert_message_stage),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_confirm),
                onClick = { if (canSubmit) onStage { onCloseModal(SettingsAdminModal.PLANNING_STAGE) } },
                enabled = canSubmit,
            ),
            secondaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_cancel),
                onClick = { onCloseModal(SettingsAdminModal.PLANNING_STAGE) },
            ),
            equalWidthActionsAtStandardTextSize = true,
            onDismissRequest = { onCloseModal(SettingsAdminModal.PLANNING_STAGE) },
        )
    }
}

@Composable
private fun ShiftPlanningObservationStatus(request: ShiftPlanningRequestObservation, isBoardUpdated: Boolean) {
    if (request.isCompletedActivation) {
        val title = if (isBoardUpdated) {
            R.string.settings_shift_planning_synced_title
        } else {
            R.string.settings_shift_planning_activation_completed_title
        }
        val message = if (isBoardUpdated) {
            R.string.settings_shift_planning_synced_message
        } else {
            R.string.settings_shift_planning_activation_pending_message
        }
        ReguertaFeedbackCard(title = stringResource(title), message = stringResource(message))
        return
    }
    if (request.mode == ShiftPlanningMode.PREVIEW && request.status == ShiftPlanningRequestStatus.FAILED) {
        val message = when (request.failure?.code) {
            "insufficient_market_members" -> R.string.settings_shift_planning_preview_failed_market
            "insufficient_delivery_members" -> R.string.settings_shift_planning_preview_failed_delivery
            else -> R.string.settings_shift_planning_preview_failed_retry
        }
        ReguertaFeedbackCard(
            title = stringResource(R.string.settings_shift_planning_preview_failed_title),
            message = stringResource(message),
        )
        return
    }
    val label = when (request.status) {
        ShiftPlanningRequestStatus.REQUESTED -> R.string.settings_shift_planning_status_requested
        ShiftPlanningRequestStatus.PROCESSING -> R.string.settings_shift_planning_status_processing
        ShiftPlanningRequestStatus.COMPLETED -> R.string.settings_shift_planning_status_completed
        ShiftPlanningRequestStatus.FAILED -> R.string.settings_shift_planning_status_failed
    }
    Text(
        text = stringResource(label),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun planningShiftCountLabel(count: Int): String =
    pluralStringResource(R.plurals.settings_shift_planning_shift_count, count, count)

@Composable
private fun PreparedShiftProposal(proposal: ShiftPlanningCandidate, members: List<Member>) {
    val spacing = ReguertaThemeTokens.spacing
    val assignmentCount = proposal.assignmentPositionCount
    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        Text(
            text = stringResource(
                R.string.settings_shift_planning_candidate_format,
                planningShiftCountLabel(proposal.positionDocumentCount),
                pluralStringResource(R.plurals.settings_shift_planning_assignment_count, assignmentCount, assignmentCount),
            ),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        proposal.positions.forEach { position ->
            val type = stringResource(
                if (position.type == ShiftPlanningRequestType.DELIVERY) {
                    R.string.settings_shift_planning_position_delivery
                } else {
                    R.string.settings_shift_planning_position_market
                },
            )
            Column(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.settings_shift_planning_position_format, position.scheduledDate, type),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
                position.assignedUserIds.forEach { userId ->
                    val assignee = members.firstOrNull { it.id == userId }?.displayName ?: userId
                    Text(
                        text = assignee,
                        modifier = Modifier.padding(start = spacing.md),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                position.helperUserId?.let { helperId ->
                    val helperName = members.firstOrNull { it.id == helperId }?.displayName ?: helperId
                    Text(
                        text = stringResource(R.string.settings_shift_planning_helper_format, helperName),
                        modifier = Modifier.padding(start = spacing.md),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val planningYearInput = InputTransformation.byValue { _, proposed ->
    proposed.filter(Char::isDigit).take(4)
}

@Composable
private fun PlanningSeasonField(state: TextFieldState, label: String) {
    OutlinedTextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        labelPosition = TextFieldLabelPosition.Above(),
        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        inputTransformation = planningYearInput,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}
