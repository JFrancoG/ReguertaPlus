package com.reguerta.user.presentation.orders

import android.graphics.Paint
import android.view.ContextThemeWrapper
import android.widget.NumberPicker
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.reguerta.user.R
import com.reguerta.user.domain.orders.OrderHistoryWeekOption
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import java.util.Locale

@Composable
internal fun OrderHistoryWeekHeader(
    selectedWeek: MyOrdersHistoryWeekPresentation?,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrderHistoryWeekNavigationButton(
            imageVector = Icons.Filled.ChevronLeft,
            enabled = canGoPrevious,
            contentDescription = stringResource(R.string.my_orders_history_previous_week),
            onClick = onPrevious,
        )
        OrderHistoryWeekPickerButton(
            title = selectedWeek?.title ?: stringResource(R.string.my_orders_history_week_fallback),
            onClick = onOpenPicker,
            modifier = Modifier.weight(1f, fill = false),
        )
        OrderHistoryWeekNavigationButton(
            imageVector = Icons.Filled.ChevronRight,
            enabled = canGoNext,
            contentDescription = stringResource(R.string.my_orders_history_next_week),
            onClick = onNext,
        )
    }
}

private val OrderHistoryWeekTouchTarget = 48.dp
private val OrderHistoryWeekControlInset = 6.dp

@Composable
private fun OrderHistoryWeekNavigationButton(
    imageVector: ImageVector,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(OrderHistoryWeekTouchTarget),
    ) {
        Box(
            modifier = Modifier
                .size(OrderHistoryWeekTouchTarget - OrderHistoryWeekControlInset * 2)
                .orderHistoryWeekControlBackground(enabled),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
                tint = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
                },
            )
        }
    }
}

@Composable
private fun OrderHistoryWeekPickerButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(vertical = OrderHistoryWeekControlInset)
                .orderHistoryWeekControlBackground(enabled = true),
        )
        TextButton(
            onClick = onClick,
            modifier = Modifier.heightIn(min = OrderHistoryWeekTouchTarget),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Modifier.orderHistoryWeekControlBackground(enabled: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    return background(
        color = colors.surfaceVariant.copy(alpha = if (enabled) 0.35f else 0.20f),
        shape = CircleShape,
    ).border(1.dp, colors.outline.copy(alpha = if (enabled) 0.32f else 0.20f), CircleShape)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrderHistoryWeekPickerDialog(
    weeks: List<OrderHistoryWeekOption>,
    locale: Locale,
    weekCopy: MyOrdersHistoryWeekCopy,
    selectedWeekKey: String?,
    onSelectionChange: (String) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onCancel,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(OrderHistoryWeekTouchTarget))
                Text(
                    text = stringResource(R.string.received_orders_history_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .semantics { heading() },
                )
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.align(Alignment.Top).size(OrderHistoryWeekTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.common_action_cancel),
                    )
                }
            }
            if (weeks.isNotEmpty()) {
                OrderHistoryNumberPickerWheel(
                    weeks = weeks,
                    locale = locale,
                    weekCopy = weekCopy,
                    selectedWeekKey = selectedWeekKey,
                    onSelectionChange = onSelectionChange,
                )
            }
            ReguertaButton(
                label = stringResource(R.string.my_orders_history_picker_select),
                onClick = onDone,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                variant = ReguertaButtonVariant.PRIMARY,
                enabled = weeks.isNotEmpty(),
                fullWidth = false,
            )
        }
    }
}

@Composable
private fun OrderHistoryNumberPickerWheel(
    weeks: List<OrderHistoryWeekOption>,
    locale: Locale,
    weekCopy: MyOrdersHistoryWeekCopy,
    selectedWeekKey: String?,
    onSelectionChange: (String) -> Unit,
) {
    val presentations = remember(weeks, locale, weekCopy) {
        weeks.map { it.toMyOrdersHistoryPresentation(locale, weekCopy) }
    }
    val selectedIndex = weeks.indexOfFirst { it.weekKey == selectedWeekKey }.takeIf { it >= 0 } ?: 0
    val colors = MaterialTheme.colorScheme
    val typeface = LocalResources.current.getFont(R.font.cabin_sketch_regular)
    val density = LocalDensity.current
    val wheelTextSize = with(density) { 16.sp.toPx() }
    val wheelTextHeight = with(density) { wheelTextSize.toDp() }
    val fadingEdgeLength = with(density) { 8.dp.roundToPx() }
    val textPaint = remember(typeface, wheelTextSize) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = wheelTextSize
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val labelWidth = with(density) { (maxWidth - 16.dp).toPx() }
        val (labels, showSelectedRange) = remember(presentations, textPaint, labelWidth) {
            val fullLabelsFit = presentations.all { textPaint.measureText(it.pickerLabel) <= labelWidth }
            val wheelLabels = when {
                fullLabelsFit -> presentations.map { it.pickerLabel }
                presentations.all { textPaint.measureText(it.title) <= labelWidth } -> presentations.map { it.title }
                else -> presentations.map { it.shortYearWeekLabel }
            }
            wheelLabels.toTypedArray() to !fullLabelsFit
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .height(maxOf(44.dp, wheelTextHeight + 16.dp))
                        .background(colors.surfaceVariant, RoundedCornerShape(12.dp)),
                )
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxOf(184.dp, wheelTextHeight * 4)),
                    factory = { viewContext ->
                        NumberPicker(
                            ContextThemeWrapper(viewContext, R.style.ThemeOverlay_Reguerta_ReceivedOrdersWeekPicker),
                        ).apply {
                            wrapSelectorWheel = false
                            setSelectionDividerHeight(0)
                            // NumberPicker resets its fading edge when it lays out the wheel.
                            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                                setFadingEdgeLength(fadingEdgeLength)
                            }
                        }
                    },
                    update = { picker ->
                        picker.setTextColor(colors.onSurface.toArgb())
                        if (picker.textSize != wheelTextSize) picker.setTextSize(wheelTextSize)
                        if (!labels.contentEquals(picker.displayedValues)) {
                            picker.displayedValues = null
                            picker.maxValue = labels.lastIndex
                            picker.displayedValues = labels
                        }
                        if (picker.value != selectedIndex) picker.value = selectedIndex
                        picker.setOnValueChangedListener { _, _, newValue ->
                            weeks.getOrNull(newValue)?.weekKey?.let(onSelectionChange)
                        }
                    },
                )
            }
            if (showSelectedRange) {
                Text(
                    text = presentations[selectedIndex].rangeLabel,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
