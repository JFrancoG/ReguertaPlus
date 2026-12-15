package com.reguerta.user.presentation.orders

import com.reguerta.user.presentation.formatting.toEuroCurrencyText
import com.reguerta.user.presentation.formatting.toQuantityText
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.google.firebase.firestore.FirebaseFirestore
import com.reguerta.user.R
import com.reguerta.user.data.orders.FirestoreOrdersRepository
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.canAccessReceivedOrders
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import com.reguerta.user.domain.orders.ReceivedOrderStatusWriteResult
import com.reguerta.user.domain.orders.ReceivedOrdersMemberGroup
import com.reguerta.user.domain.orders.ReceivedOrdersMemberLine
import com.reguerta.user.domain.orders.ReceivedOrdersProductRow
import com.reguerta.user.domain.orders.ReceivedOrdersSnapshot
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.theme.ReguertaTheme
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import java.util.Locale

@Composable
internal fun ReceivedOrdersRoute(
    modifier: Modifier = Modifier,
    currentMember: Member?,
    shifts: List<ShiftAssignment>,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    nowOverrideMillis: Long?,
    sessionEpoch: Long,
) {
    val firestore = remember { FirebaseFirestore.getInstance() }
    val repository = remember(firestore) { FirestoreOrdersRepository(firestore = firestore) }
    val viewModel: ReceivedOrdersViewModel = viewModel(
        factory = ReceivedOrdersViewModelFactory(repository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveNowMillis = remember(nowOverrideMillis) { nowOverrideMillis ?: System.currentTimeMillis() }

    LaunchedEffect(
        currentMember?.id,
        currentMember?.canAccessReceivedOrders,
        shifts,
        defaultDeliveryDayOfWeek,
        deliveryCalendarOverrides,
        effectiveNowMillis,
        sessionEpoch,
    ) {
        viewModel.appear(
            ReceivedOrdersContext(
                producerId = currentMember?.id,
                isProducer = currentMember?.canAccessReceivedOrders == true,
                shifts = shifts,
                defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                nowMillis = effectiveNowMillis,
                sessionEpoch = sessionEpoch,
            ),
        )
    }

    DisposableEffect(viewModel) {
        onDispose { viewModel.leaveStatusFeedbackVisit() }
    }

    ReceivedOrdersContent(
        state = state,
        onSelectTab = viewModel::selectTab,
        onRetry = viewModel::retry,
        onSelectStatus = viewModel::updateProducerStatus,
        modifier = modifier,
    )

    state.statusWriteFailure?.let { failure ->
        ReceivedOrdersStatusFailureDialog(
            failure = failure,
            onDismiss = { viewModel.dismissStatusWriteFailure(failure) },
        )
    }
}

@Composable
private fun ReceivedOrdersStatusFailureDialog(
    failure: ReceivedOrderStatusWriteFailure,
    onDismiss: () -> Unit,
) {
    val messageRes = when (failure.targetStatus) {
        ReceivedOrderProducerStatus.PREPARED -> R.string.received_orders_status_mark_prepared_failed_message
        ReceivedOrderProducerStatus.DELIVERED -> R.string.received_orders_status_mark_delivered_failed_message
        ReceivedOrderProducerStatus.READ -> R.string.received_orders_status_mark_received_failed_message
        else -> R.string.received_orders_status_update_failed
    }
    val detailRes = if (failure.result == ReceivedOrderStatusWriteResult.PERMISSION_DENIED) {
        R.string.received_orders_status_update_permission_denied
    } else {
        R.string.received_orders_status_update_try_again
    }
    ReguertaDialog(
        type = ReguertaDialogType.ERROR,
        title = stringResource(R.string.received_orders_status_update_error_title),
        message = stringResource(messageRes, stringResource(detailRes)),
        primaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_accept),
            onClick = onDismiss,
        ),
    )
}

@Composable
private fun ReceivedOrdersContent(
    state: ReceivedOrdersUiState,
    onSelectTab: (ReceivedOrdersRouteTab) -> Unit,
    onRetry: () -> Unit,
    onSelectStatus: (String, ReceivedOrderProducerStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.received_orders_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            ReceivedOrdersTabs(
                isProductSelected = state.selectedTab == ReceivedOrdersRouteTab.BY_PRODUCT,
                onSelectProducts = { onSelectTab(ReceivedOrdersRouteTab.BY_PRODUCT) },
                onSelectMembers = { onSelectTab(ReceivedOrdersRouteTab.BY_MEMBER) },
            )

            when (val loadState = state.loadState) {
                ReceivedOrdersLoadState.Idle -> {
                    if (!state.isProducer) {
                        ReceivedOrdersInfoCard(
                            title = stringResource(R.string.received_orders_producer_only_title),
                            body = stringResource(R.string.received_orders_producer_only_body),
                        )
                    } else {
                        ReceivedOrdersWindowClosedCard()
                    }
                }

                ReceivedOrdersLoadState.Loading -> ReceivedOrdersLoadingIndicator(
                    modifier = Modifier.weight(1f),
                )

                ReceivedOrdersLoadState.Empty -> ReceivedOrdersInfoCard(
                    title = stringResource(R.string.received_orders_empty_title),
                    body = stringResource(R.string.received_orders_empty_body_format, state.window.targetWeekKey),
                )

                ReceivedOrdersLoadState.Error -> ReceivedOrdersErrorCard(onRetry = onRetry)

                is ReceivedOrdersLoadState.Loaded -> ReceivedOrdersSummaryList(
                    snapshot = loadState.snapshot,
                    selectedTab = state.selectedTab,
                    updatingStatusOrderId = state.updatingStatusOrderId,
                    onSelectStatus = onSelectStatus,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val loadedSnapshot = (state.loadState as? ReceivedOrdersLoadState.Loaded)?.snapshot
        if (loadedSnapshot != null && state.selectedTab == ReceivedOrdersRouteTab.BY_MEMBER) {
            ReceivedOrdersTotalBar(
                total = loadedSnapshot.generalTotal,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun ReceivedOrdersWindowClosedCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.received_orders_window_closed_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.received_orders_window_closed_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                )
            }
        }
    }
}

private val ReceivedOrdersTabVerticalTouchInset = 10.dp

@Composable
internal fun ReceivedOrdersTabs(
    isProductSelected: Boolean,
    onSelectProducts: () -> Unit,
    onSelectMembers: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(vertical = ReceivedOrdersTabVerticalTouchInset)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f), CircleShape),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReceivedOrdersRouteTabButton(
                label = stringResource(R.string.received_orders_tab_by_product),
                selected = isProductSelected,
                onClick = onSelectProducts,
                modifier = Modifier.weight(1f),
            )
            ReceivedOrdersRouteTabButton(
                label = stringResource(R.string.received_orders_tab_by_member),
                selected = !isProductSelected,
                onClick = onSelectMembers,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ReceivedOrdersRouteTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(vertical = ReceivedOrdersTabVerticalTouchInset + 2.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = ReceivedOrdersTabVerticalTouchInset + 4.dp),
        )
    }
}

@Composable
private fun ReceivedOrdersLoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.4.dp)
    }
}

@Composable
private fun ReceivedOrdersErrorCard(onRetry: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.received_orders_error_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.received_orders_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRetry) {
                Text(stringResource(R.string.received_orders_retry))
            }
        }
    }
}

@Composable
private fun ReceivedOrdersSummaryList(
    snapshot: ReceivedOrdersSnapshot,
    selectedTab: ReceivedOrdersRouteTab,
    updatingStatusOrderId: String?,
    onSelectStatus: (String, ReceivedOrderProducerStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigationBarBottomPadding = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val listBottomPadding = if (selectedTab == ReceivedOrdersRouteTab.BY_MEMBER) 120.dp else 24.dp

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            bottom = navigationBarBottomPadding + listBottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (selectedTab == ReceivedOrdersRouteTab.BY_PRODUCT) {
            if (snapshot.preparationProductRows.isEmpty()) {
                item {
                    MyOrderNotice(
                        message = stringResource(R.string.received_orders_preparation_products_empty),
                        messageStyle = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            items(
                items = snapshot.preparationProductRows,
                key = ReceivedOrdersProductRow::id,
            ) { row ->
                ReceivedOrdersProductCard(row = row)
            }
        } else {
            items(
                items = snapshot.byMemberGroups,
                key = ReceivedOrdersMemberGroup::id,
            ) { group ->
                ReceivedOrdersMemberCard(
                    group = group,
                    isUpdatingStatus = updatingStatusOrderId == group.orderId,
                    statusActionsEnabled = updatingStatusOrderId == null,
                    onSelectStatus = { status -> onSelectStatus(group.orderId, status) },
                )
            }
        }
    }
}

@Composable
internal fun receivedOrdersCardBackground(): Color =
    MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)

@Composable
private fun ReceivedOrdersProductCard(row: ReceivedOrdersProductRow) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = receivedOrdersCardBackground(),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Box(
                modifier = Modifier.width(76.dp),
                contentAlignment = Alignment.Center,
            ) {
                val unavailableProductPainter = painterResource(R.drawable.product_no_available)
                if (!row.productImageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = row.productImageUrl,
                        contentDescription = row.productName,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                        error = unavailableProductPainter,
                        fallback = unavailableProductPainter,
                    )
                } else {
                    Image(
                        painter = unavailableProductPainter,
                        contentDescription = null,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            ReceivedOrdersVerticalDivider(height = 72.dp)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = row.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = row.packagingLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            ReceivedOrdersVerticalDivider(height = 72.dp)

            ReceivedOrdersProductQuantity(row, modifier = Modifier.width(88.dp))
        }
    }
}

@Composable
internal fun ReceivedOrdersProductQuantity(row: ReceivedOrdersProductRow, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = receivedOrdersQuantityText(row.totalQuantity, row.isBulkWeight),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = row.quantityUnitLabel(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ReceivedOrdersMemberCard(
    group: ReceivedOrdersMemberGroup,
    isUpdatingStatus: Boolean,
    onSelectStatus: (ReceivedOrderProducerStatus) -> Unit,
    statusActionsEnabled: Boolean = true,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = receivedOrdersCardBackground(),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = group.consumerDisplayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f))

            group.lines.forEachIndexed { index, line ->
                ReceivedOrdersMemberLineRow(line = line)
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(
                        alpha = if (index < group.lines.lastIndex) 0.55f else 0.8f,
                    ),
                )
            }

            Text(
                text = stringResource(R.string.received_orders_member_total_format, group.total.toEuroCurrencyText()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
            )

            ReceivedOrdersStatusFooter(
                status = group.producerStatus,
                isUpdatingStatus = isUpdatingStatus,
                enabled = statusActionsEnabled,
                onSelectStatus = onSelectStatus,
            )
        }
    }
}

@Composable
private fun ReceivedOrdersStatusFooter(
    status: ReceivedOrderProducerStatus,
    isUpdatingStatus: Boolean,
    enabled: Boolean,
    onSelectStatus: (ReceivedOrderProducerStatus) -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    val targets = status.preparationTargets
    val hasMultipleActions = targets.size > 1
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMultipleActions) ReceivedOrdersStatusLabel(status = status)
        if (hasMultipleActions && isUpdatingStatus) {
            ReceivedOrdersStatusProgress()
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
                maxItemsInEachRow = if (LocalDensity.current.fontScale >= 1.3f) 1 else 2,
            ) {
                if (!hasMultipleActions) ReceivedOrdersStatusLabel(status = status)
                targets.forEach { targetStatus ->
                    ReceivedOrdersStatusAction(
                        targetStatus = targetStatus,
                        isUpdatingStatus = isUpdatingStatus,
                        enabled = enabled,
                        onClick = { onSelectStatus(targetStatus) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceivedOrdersStatusLabel(status: ReceivedOrderProducerStatus) {
    val statusColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (status == ReceivedOrderProducerStatus.PREPARED) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = statusColor,
            )
        }
        Text(
            text = stringResource(R.string.common_status_format, status.receivedOrdersStatusLabel()),
            style = MaterialTheme.typography.labelMedium,
            color = statusColor,
        )
    }
}

@Composable
private fun ReceivedOrdersStatusAction(
    targetStatus: ReceivedOrderProducerStatus,
    isUpdatingStatus: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val primaryAction = targetStatus == ReceivedOrderProducerStatus.PREPARED ||
        targetStatus == ReceivedOrderProducerStatus.DELIVERED
    val actionLabelRes = when (targetStatus) {
        ReceivedOrderProducerStatus.PREPARED -> R.string.received_orders_mark_prepared
        ReceivedOrderProducerStatus.DELIVERED -> R.string.received_orders_mark_delivered
        ReceivedOrderProducerStatus.UNREAD,
        ReceivedOrderProducerStatus.READ,
            -> R.string.received_orders_mark_received
    }
    val colors = MaterialTheme.colorScheme
    val spacing = ReguertaThemeTokens.spacing
    val containerColor = when {
        !enabled -> colors.surfaceContainerHigh
        primaryAction -> colors.primary
        else -> colors.surface
    }
    val contentColor = when {
        !enabled -> colors.onSurface
        primaryAction -> colors.onPrimary
        else -> colors.primary
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { role = Role.Button },
        shape = RoundedCornerShape(percent = 50),
        color = containerColor,
        contentColor = contentColor,
        border = if (primaryAction) null else BorderStroke(1.dp, colors.outline),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .padding(horizontal = spacing.md, vertical = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isUpdatingStatus) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = contentColor)
            }
            Text(
                text = stringResource(if (isUpdatingStatus) R.string.received_orders_status_updating else actionLabelRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ReceivedOrdersStatusProgress() {
    val spacing = ReguertaThemeTokens.spacing
    Row(
        modifier = Modifier.heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            text = stringResource(R.string.received_orders_status_updating),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ReceivedOrdersVerticalDivider(height: Dp) {
    Box(
        modifier = Modifier
            .size(width = 1.dp, height = height)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    )
}

@Composable
private fun ReceivedOrdersMemberLineRow(line: ReceivedOrdersMemberLine) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = line.productName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = line.packagingLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReceivedOrdersPickupNotice(line)
        }

        ReceivedOrdersVerticalDivider(height = 50.dp)

        Column(
            modifier = Modifier.width(112.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ReceivedOrdersMemberQuantity(line)
            Text(
                text = line.subtotal.toEuroCurrencyText(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ReceivedOrdersInfoCard(
    title: String,
    body: String,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ReceivedOrdersPickupNotice(line: ReceivedOrdersMemberLine) {
    if (line.skipsEcoBasketPickup) {
        Text(
            text = stringResource(R.string.received_orders_no_eco_basket_pickup_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ReceivedOrdersMemberQuantity(line: ReceivedOrdersMemberLine) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = receivedOrdersQuantityText(line.quantity, line.isBulkWeight),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = if (line.isBulkWeight) line.quantityUnitLabel() else "(${line.quantityUnitLabel()})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReceivedOrdersTotalBar(
    total: Double,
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
            text = stringResource(R.string.received_orders_general_total_format, total.toEuroCurrencyText()),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
internal fun ReceivedOrderProducerStatus.receivedOrdersStatusLabel(): String =
    when (this) {
        ReceivedOrderProducerStatus.UNREAD,
        ReceivedOrderProducerStatus.READ,
            -> stringResource(R.string.received_orders_status_received)
        ReceivedOrderProducerStatus.PREPARED -> stringResource(R.string.received_orders_status_prepared)
        ReceivedOrderProducerStatus.DELIVERED -> stringResource(R.string.received_orders_status_delivered)
    }

@Composable
private fun receivedOrdersQuantityText(quantity: Double, isBulkWeight: Boolean): String {
    if (isBulkWeight) return quantity.toQuantityText(LocalLocale.current.platformLocale)
    return quantity.toReceivedOrdersDecimal()
}

private fun Double.toReceivedOrdersDecimal(): String {
    if (this % 1.0 == 0.0) {
        return toLong().toString()
    }
    return String.format(Locale.US, "%.2f", this)
        .trimEnd('0')
        .trimEnd('.')
}

@Preview(name = "Received orders by product - dark", widthDp = 390, heightDp = 420)
@Composable
private fun ReceivedOrdersProductCardsDarkPreview() {
    ReguertaTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReceivedOrdersProductCard(
                row = ReceivedOrdersProductRow(
                    productId = "bread",
                    productName = "100% integral trigo",
                    productImageUrl = null,
                    packagingLine = "Pieza 750 gramos",
                    totalQuantity = 2.0,
                    quantityUnitSingular = "Pieza",
                    quantityUnitPlural = "Piezas",
                ),
            )
            ReceivedOrdersProductCard(
                row = ReceivedOrdersProductRow(
                    productId = "bagels",
                    productName = "Bagels",
                    productImageUrl = null,
                    packagingLine = "Paquete 6 unidades",
                    totalQuantity = 1.0,
                    quantityUnitSingular = "Paquete",
                    quantityUnitPlural = "Paquetes",
                ),
            )
        }
    }
}

@Preview(name = "Received orders by member - dark", widthDp = 390, heightDp = 520)
@Composable
private fun ReceivedOrdersMemberCardsDarkPreview() {
    ReguertaTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReceivedOrdersMemberCard(
                group = ReceivedOrdersMemberGroup(
                    id = "member",
                    orderId = "order",
                    consumerDisplayName = "Ana Plazuelo",
                    producerStatus = ReceivedOrderProducerStatus.DELIVERED,
                    lines = listOf(
                        ReceivedOrdersMemberLine(
                            id = "line-1",
                            productName = "100% espelta",
                            packagingLine = "Pieza 750 gramos",
                            quantity = 1.0,
                            quantityUnitSingular = "Pieza",
                            quantityUnitPlural = "Piezas",
                            subtotal = 6.0,
                        ),
                        ReceivedOrdersMemberLine(
                            id = "line-2",
                            productName = "Semintegral con semillas",
                            packagingLine = "Pieza 750 gramos aprox.",
                            quantity = 1.0,
                            quantityUnitSingular = "Pieza",
                            quantityUnitPlural = "Piezas",
                            subtotal = 4.6,
                        ),
                    ),
                    total = 10.6,
                ),
                isUpdatingStatus = false,
                onSelectStatus = {},
            )
        }
    }
}
