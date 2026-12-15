package com.reguerta.user.presentation.orders

import com.reguerta.user.presentation.formatting.toEuroCurrencyText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.reguerta.user.R
import com.reguerta.user.data.orders.FirestoreOrdersRepository
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.orders.OrderHistoryWeekOption
import com.reguerta.user.domain.orders.OrderSummaryGroup
import com.reguerta.user.domain.orders.OrderSummarySnapshot
import com.reguerta.user.domain.orders.orderHistoryWeekOption
import java.util.Locale

internal data class MyOrdersHistoryWeekCopy(
    val weekLabel: String,
    val shortWeekLabel: String,
)

internal data class MyOrdersHistoryWeekPresentation(
    val rangeLabel: String,
    val title: String,
    val shortYearWeekLabel: String,
    val pickerLabel: String,
)

internal fun OrderHistoryWeekOption.toMyOrdersHistoryPresentation(
    locale: Locale,
    copy: MyOrdersHistoryWeekCopy,
): MyOrdersHistoryWeekPresentation {
    val localizedRange = orderHistoryWeekOption(weekKey, locale)?.rangeLabel ?: rangeLabel
    val title = "$weekYear ${copy.weekLabel} $weekNumber"
    val shortYearWeekLabel = "$weekYear ${copy.shortWeekLabel} $weekNumber"
    return MyOrdersHistoryWeekPresentation(
        rangeLabel = localizedRange,
        title = title,
        shortYearWeekLabel = shortYearWeekLabel,
        pickerLabel = "$localizedRange · $shortYearWeekLabel",
    )
}

internal fun localizedGenericOrderHistoryQuantityLabel(
    rawLabel: String,
    locale: Locale,
    singleLabel: String,
    pluralFormat: String,
): String {
    val quantity = GENERIC_UNIT_PATTERN.matchEntire(rawLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: return rawLabel
    return if (quantity == 1) singleLabel else String.format(locale, pluralFormat, quantity)
}

private val GENERIC_UNIT_PATTERN = Regex(
    pattern = """\s*(\d+)\s+ud(?:s|\(s\))?\.?\s*""",
    option = RegexOption.IGNORE_CASE,
)

@Composable
internal fun MyOrdersHistoryRoute(
    modifier: Modifier = Modifier,
    currentMember: Member?,
    nowOverrideMillis: Long?,
) {
    val firestore = remember { FirebaseFirestore.getInstance() }
    val repository = remember(firestore) { FirestoreOrdersRepository(firestore = firestore) }
    val viewModel: MyOrdersHistoryViewModel = viewModel(
        factory = MyOrdersHistoryViewModelFactory(repository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveNowMillis = remember(nowOverrideMillis) { nowOverrideMillis ?: System.currentTimeMillis() }

    LaunchedEffect(currentMember?.id, effectiveNowMillis) {
        viewModel.appear(
            MyOrdersHistoryContext(
                currentMemberId = currentMember?.id,
                nowMillis = effectiveNowMillis,
            ),
        )
    }
    MyOrdersHistoryContent(
        state = state,
        onPrevious = viewModel::selectPreviousWeek,
        onNext = viewModel::selectNextWeek,
        onRetry = viewModel::retry,
        onOpenPicker = viewModel::presentWeekPicker,
        onDismissPicker = viewModel::dismissWeekPicker,
        onPickerSelection = viewModel::setPickerSelection,
        onCommitPicker = viewModel::commitPickerSelection,
        modifier = modifier,
    )
}

@Composable
private fun MyOrdersHistoryContent(
    state: MyOrdersHistoryUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onOpenPicker: () -> Unit,
    onDismissPicker: () -> Unit,
    onPickerSelection: (String) -> Unit,
    onCommitPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val weekCopy = MyOrdersHistoryWeekCopy(
        weekLabel = stringResource(R.string.my_orders_history_week_label),
        shortWeekLabel = stringResource(R.string.my_orders_history_week_short_label),
    )
    val selectedWeekPresentation = state.selectedWeek?.toMyOrdersHistoryPresentation(locale, weekCopy)

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            selectedWeekPresentation?.let { week ->
                Text(
                    text = week.rangeLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OrderHistoryWeekHeader(
                selectedWeek = selectedWeekPresentation,
                canGoPrevious = state.canGoPrevious,
                canGoNext = state.canGoNext,
                onPrevious = onPrevious,
                onNext = onNext,
                onOpenPicker = onOpenPicker,
            )

            when (val loadState = state.loadState) {
                MyOrdersHistoryLoadState.Idle,
                MyOrdersHistoryLoadState.Loading -> OrderHistoryLoadingIndicator(
                    modifier = Modifier.weight(1f),
                )

                MyOrdersHistoryLoadState.Empty -> MyOrderNotice(
                    message = stringResource(R.string.my_orders_history_empty),
                )

                MyOrdersHistoryLoadState.Error -> MyOrderRetryNotice(
                    message = stringResource(R.string.my_orders_history_error),
                    onRetry = onRetry,
                )

                is MyOrdersHistoryLoadState.Loaded -> OrderSummaryList(
                    snapshot = loadState.snapshot,
                    locale = locale,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val loadedSnapshot = (state.loadState as? MyOrdersHistoryLoadState.Loaded)?.snapshot
        if (loadedSnapshot != null && !state.isWeekPickerVisible) {
            OrderSummaryTotalBar(
                snapshot = loadedSnapshot,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (state.isWeekPickerVisible) {
        OrderHistoryWeekPickerDialog(
            weeks = state.availableWeeks,
            locale = locale,
            weekCopy = weekCopy,
            selectedWeekKey = state.pickerSelectedWeekKey ?: state.selectedWeekKey,
            onSelectionChange = onPickerSelection,
            onCancel = onDismissPicker,
            onDone = onCommitPicker,
        )
    }
}

@Composable
private fun OrderHistoryLoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.4.dp)
    }
}

@Composable
private fun OrderSummaryList(
    snapshot: OrderSummarySnapshot,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(
            items = snapshot.groups,
            key = OrderSummaryGroup::vendorId,
        ) { group ->
            OrderSummaryProducerCard(group = group, locale = locale)
        }
    }
}

@Composable
private fun OrderSummaryProducerCard(group: OrderSummaryGroup, locale: Locale) {
    val singleQuantityLabel = stringResource(R.string.my_order_quantity_single)
    val pluralQuantityFormat = stringResource(R.string.my_order_quantity_plural_format)
    val noPickupNote = stringResource(R.string.my_order_no_eco_basket_pickup_note)
    PersonalOrderSummaryProducerCard(
        companyName = group.companyName,
        lines = group.lines.map { line ->
            PersonalOrderSummaryLineUi(
                productName = line.productName,
                packagingLine = line.packagingLine,
                quantityLabel = localizedGenericOrderHistoryQuantityLabel(
                    rawLabel = line.quantityLabel,
                    locale = locale,
                    singleLabel = singleQuantityLabel,
                    pluralFormat = pluralQuantityFormat,
                ),
                subtotal = line.subtotal,
                note = noPickupNote.takeIf { line.skipsEcoBasketPickup },
            )
        },
        subtotal = group.subtotal,
    )
}

@Composable
private fun OrderSummaryTotalBar(
    snapshot: OrderSummarySnapshot,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary,
    ) {
        Text(
            text = stringResource(
                R.string.my_order_confirmed_total_sum_format,
                snapshot.total.toEuroCurrencyText(),
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}
