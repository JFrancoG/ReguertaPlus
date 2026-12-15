package com.reguerta.user.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.calendar.DeliveryCalendarZoneId
import com.reguerta.user.domain.orders.orderHistoryWeekOption
import com.reguerta.user.domain.products.EcoBasketPricingErrorReason
import com.reguerta.user.domain.products.EcoBasketPricingException
import com.reguerta.user.domain.products.EcoBasketPricingWeek
import com.reguerta.user.domain.products.toEcoBasketPriceCents
import com.reguerta.user.domain.products.toEuroPrice
import com.reguerta.user.presentation.formatting.toEuroCurrencyText
import com.reguerta.user.ui.components.ReguertaMessageCard
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaInputField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun AdminEcoBasketPriceSection(
    isSheetVisible: Boolean,
    onOpenSheet: () -> Unit,
    onDismissSheet: () -> Unit,
    onLoadWeeks: suspend () -> List<EcoBasketPricingWeek>,
    onSchedule: suspend (String, Long) -> List<EcoBasketPricingWeek>,
) {
    var savedPrice by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val locale = LocalConfiguration.current.locales[0]
    Text(
        text = stringResource(R.string.settings_eco_basket_price_title),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = stringResource(R.string.settings_eco_basket_price_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        ReguertaButton(
            label = stringResource(R.string.settings_eco_basket_price_action),
            onClick = onOpenSheet,
            fullWidth = false,
        )
    }
    if (isSheetVisible) {
        EcoBasketPriceSheet(
            locale = locale,
            onDismiss = onDismissSheet,
            onLoadWeeks = onLoadWeeks,
            onSchedule = onSchedule,
            onSaved = { weekKey, priceCents ->
                savedPrice = weekKey to priceCents
                onDismissSheet()
            },
        )
    } else {
        savedPrice?.let { (weekKey, cents) ->
            ReguertaDialog(
                type = ReguertaDialogType.INFO,
                title = stringResource(R.string.settings_eco_basket_price_saved),
                message = stringResource(
                    R.string.settings_eco_basket_price_saved_message,
                    cents.toEuroPrice().toEuroCurrencyText(),
                    ecoBasketPriceWeekLabel(weekKey, locale),
                ),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = { savedPrice = null },
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EcoBasketPriceSheet(
    locale: Locale,
    onDismiss: () -> Unit,
    onLoadWeeks: suspend () -> List<EcoBasketPricingWeek>,
    onSchedule: suspend (String, Long) -> List<EcoBasketPricingWeek>,
    onSaved: (String, Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val loadWeeks by rememberUpdatedState(onLoadWeeks)
    var weeks by remember { mutableStateOf<List<EcoBasketPricingWeek>?>(null) }
    var loadRevision by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<Int?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<Int?>(null) }
    var chosenWeekKey by rememberSaveable { mutableStateOf<String?>(null) }
    var priceDraft by rememberSaveable { mutableStateOf("") }
    val selectedWeek = weeks?.firstOrNull { it.weekKey == chosenWeekKey } ?: weeks?.firstOrNull()
    val priceCents = priceDraft.toEcoBasketPriceCents()
    LaunchedEffect(loadRevision) {
        loadError = null
        weeks = null
        weeks = try {
            loadWeeks()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            loadError = when ((error as? EcoBasketPricingException)?.reason) {
                EcoBasketPricingErrorReason.LEGACY_CONFLICT -> R.string.settings_eco_basket_price_legacy_conflict
                else -> R.string.settings_eco_basket_price_load_failed
            }
            null
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        BackHandler(enabled = isSaving) {
            // Keep the saving UI visible until the scheduled price returns a result.
        }
        Column(
            modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.settings_eco_basket_price_title),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(onClick = onDismiss, enabled = !isSaving) {
                    Icon(Icons.Filled.Close, stringResource(R.string.common_action_close))
                }
            }
            val loadErrorMessage = loadError
            when {
                loadErrorMessage != null -> ReguertaMessageCard(stringResource(loadErrorMessage)) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ReguertaButton(
                            label = stringResource(R.string.products_retry),
                            onClick = { loadRevision += 1 },
                            modifier = Modifier.widthIn(min = maxWidth / 2),
                            fullWidth = LocalDensity.current.fontScale >= 1.3f,
                        )
                    }
                }
                weeks == null -> ReguertaMessageCard(stringResource(R.string.settings_eco_basket_price_weeks_loading))
                selectedWeek == null -> ReguertaMessageCard(stringResource(R.string.settings_eco_basket_price_no_weeks))
                else -> {
                    EcoBasketPriceWeekField(
                        weeks = weeks.orEmpty(),
                        selectedWeek = selectedWeek,
                        locale = locale,
                        enabled = !isSaving,
                        onSelect = {
                            chosenWeekKey = it
                            priceDraft = ""
                            saveError = null
                        },
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_eco_basket_price_opens_at,
                            ecoBasketOrdersOpenLabel(selectedWeek.ordersOpenAtMillis, locale),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    selectedWeek.priceCents?.let { current ->
                        Text(
                            text = stringResource(
                                if (selectedWeek.scheduledPriceCents == null) {
                                    R.string.settings_eco_basket_price_expected
                                } else {
                                    R.string.settings_eco_basket_price_scheduled
                                },
                                current.toEuroPrice().toEuroCurrencyText(),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    ReguertaInputField(
                        label = stringResource(R.string.settings_eco_basket_price_amount),
                        value = priceDraft,
                        onValueChange = {
                            priceDraft = it
                            saveError = null
                        },
                        enabled = !isSaving,
                        keyboardType = KeyboardType.Decimal,
                        uppercaseLabel = false,
                    )
                    saveError?.let { message -> ReguertaMessageCard(stringResource(message)) }
                    ReguertaButton(
                        label = stringResource(R.string.settings_eco_basket_price_action),
                        enabled = priceCents != null && !isSaving,
                        loading = isSaving,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        fullWidth = false,
                        onClick = {
                            if (!isSaving && priceCents != null) {
                                isSaving = true
                                focusManager.clearFocus()
                                scope.launch {
                                    try {
                                        onSchedule(selectedWeek.weekKey, priceCents)
                                        onSaved(selectedWeek.weekKey, priceCents)
                                    } catch (cancellation: CancellationException) {
                                        throw cancellation
                                    } catch (error: Exception) {
                                        saveError = when ((error as? EcoBasketPricingException)?.reason) {
                                            EcoBasketPricingErrorReason.WEEK_OPEN -> {
                                                loadRevision += 1
                                                R.string.settings_eco_basket_price_week_open
                                            }
                                            EcoBasketPricingErrorReason.LEGACY_CONFLICT ->
                                                R.string.settings_eco_basket_price_legacy_conflict
                                            null -> R.string.settings_eco_basket_price_save_failed
                                        }
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EcoBasketPriceWeekField(
    weeks: List<EcoBasketPricingWeek>,
    selectedWeek: EcoBasketPricingWeek,
    locale: Locale,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }) {
        ReguertaInputField(
            label = stringResource(R.string.settings_eco_basket_price_apply_from),
            value = ecoBasketPriceWeekLabel(selectedWeek.weekKey, locale),
            onValueChange = {},
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled),
            enabled = enabled,
            readOnly = true,
            trailing = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = false,
            uppercaseLabel = false,
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            weeks.forEach { week ->
                val isSelected = week.weekKey == selectedWeek.weekKey
                DropdownMenuItem(
                    text = { Text(ecoBasketPriceWeekLabel(week.weekKey, locale)) },
                    modifier = Modifier.semantics { selected = isSelected },
                    leadingIcon = {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Spacer(Modifier.size(24.dp))
                        }
                    },
                    onClick = {
                        onSelect(week.weekKey)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ecoBasketPriceWeekLabel(weekKey: String, locale: Locale): String {
    val week = orderHistoryWeekOption(weekKey, locale) ?: return weekKey
    return stringResource(R.string.settings_eco_basket_price_week_label, week.weekNumber, week.weekYear, week.rangeLabel)
}

private fun ecoBasketOrdersOpenLabel(millis: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(locale)
        .format(Instant.ofEpochMilli(millis).atZone(DeliveryCalendarZoneId))
