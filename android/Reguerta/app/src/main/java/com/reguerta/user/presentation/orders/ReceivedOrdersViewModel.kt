package com.reguerta.user.presentation.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.orders.OrdersRepository
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import com.reguerta.user.domain.orders.ReceivedOrderStatusWriteResult
import com.reguerta.user.domain.orders.ReceivedOrdersSnapshot
import com.reguerta.user.domain.orders.toIsoWeekStartDate
import com.reguerta.user.domain.orders.toIsoWeekKey
import com.reguerta.user.domain.shifts.ShiftAssignment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

enum class ReceivedOrdersRouteTab {
    BY_PRODUCT,
    BY_MEMBER,
}

data class ReceivedOrdersWindow(
    val isEnabled: Boolean,
    val targetWeekKey: String,
)

data class ReceivedOrdersContext(
    val producerId: String? = null,
    val isProducer: Boolean = false,
    val shifts: List<ShiftAssignment> = emptyList(),
    val defaultDeliveryDayOfWeek: DeliveryWeekday? = null,
    val deliveryCalendarOverrides: List<DeliveryCalendarOverride> = emptyList(),
    val nowMillis: Long = 0L,
    val sessionEpoch: Long = 0L,
) {
    val window: ReceivedOrdersWindow
        get() = resolveReceivedOrdersWindow(
            nowMillis = nowMillis,
            defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
            deliveryCalendarOverrides = deliveryCalendarOverrides,
            shifts = shifts,
        )

    val identity: String
        get() = listOf(
            producerId.orEmpty(),
            isProducer.toString(),
            window.isEnabled.toString(),
            window.targetWeekKey,
            shifts.joinToString(separator = ",") { shift ->
                "${shift.id}:${shift.type}:${shift.dateMillis}:${shift.status}:${shift.updatedAtMillis}"
            },
            deliveryCalendarOverrides.joinToString(separator = ",") { override ->
                "${override.weekKey}:${override.deliveryDateMillis}:${override.ordersOpenAtMillis}:${override.ordersCloseAtMillis}:${override.updatedAtMillis}"
            },
            defaultDeliveryDayOfWeek?.name.orEmpty(),
        ).joinToString(separator = "|")
}

sealed interface ReceivedOrdersLoadState {
    data object Idle : ReceivedOrdersLoadState
    data object Loading : ReceivedOrdersLoadState
    data class Loaded(val snapshot: ReceivedOrdersSnapshot) : ReceivedOrdersLoadState
    data object Empty : ReceivedOrdersLoadState
    data object Error : ReceivedOrdersLoadState
}

data class ReceivedOrdersUiState(
    val selectedTab: ReceivedOrdersRouteTab = ReceivedOrdersRouteTab.BY_PRODUCT,
    val isProducer: Boolean = false,
    val window: ReceivedOrdersWindow = ReceivedOrdersWindow(isEnabled = false, targetWeekKey = ""),
    val loadState: ReceivedOrdersLoadState = ReceivedOrdersLoadState.Idle,
    val updatingStatusOrderId: String? = null,
    val statusWriteFailure: ReceivedOrderStatusWriteFailure? = null,
)

class ReceivedOrderStatusWriteFailure(
    val targetStatus: ReceivedOrderProducerStatus,
    val result: ReceivedOrderStatusWriteResult,
)

class ReceivedOrdersViewModel(
    private val ordersRepository: OrdersRepository,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReceivedOrdersUiState())
    val uiState: StateFlow<ReceivedOrdersUiState> = _uiState.asStateFlow()

    private var context = ReceivedOrdersContext()
    private var loadedScope: OrdersScope? = null
    private var loadGeneration = 0L
    private var statusFeedbackGeneration = 0L
    private var acknowledgedStatusDuringLoad: Pair<String, ReceivedOrderProducerStatus>? = null

    private data class OrdersScope(val producerId: String, val weekKey: String, val sessionEpoch: Long)

    private fun ReceivedOrdersContext.ordersScope(): OrdersScope? {
        val producerId = producerId?.takeIf(String::isNotBlank) ?: return null
        val window = window
        if (!isProducer || !window.isEnabled) return null
        return OrdersScope(producerId, window.targetWeekKey, sessionEpoch)
    }

    fun appear(context: ReceivedOrdersContext) {
        if (this.context.ordersScope() != context.ordersScope()) {
            leaveStatusFeedbackVisit()
        }
        this.context = context
        viewModelScope.launch {
            loadIfNeeded()
        }
    }

    fun selectTab(tab: ReceivedOrdersRouteTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun retry() {
        viewModelScope.launch {
            loadIfNeeded(force = true)
        }
    }

    fun leaveStatusFeedbackVisit() {
        // A successful write can still update the order after returning, but its failure belongs to this visit.
        statusFeedbackGeneration++
        _uiState.update { it.copy(statusWriteFailure = null) }
    }

    fun dismissStatusWriteFailure(failure: ReceivedOrderStatusWriteFailure) {
        _uiState.update { state ->
            if (state.statusWriteFailure === failure) state.copy(statusWriteFailure = null) else state
        }
    }

    fun updateProducerStatus(orderId: String, status: ReceivedOrderProducerStatus) {
        val state = _uiState.value
        if (state.updatingStatusOrderId != null || state.statusWriteFailure != null) return
        val scope = context.ordersScope() ?: return
        if (loadedScope != scope) return
        val currentSnapshot = (state.loadState as? ReceivedOrdersLoadState.Loaded)?.snapshot ?: return
        val group = currentSnapshot.byMemberGroups.firstOrNull { it.orderId == orderId } ?: return
        if (status !in group.producerStatus.preparationTargets) return

        val feedbackGeneration = statusFeedbackGeneration
        _uiState.update { it.copy(updatingStatusOrderId = orderId) }
        viewModelScope.launch {
            val result = try {
                ordersRepository.updateReceivedOrderProducerStatus(
                    orderId = orderId,
                    producerId = scope.producerId,
                    status = status,
                    nowMillis = nowMillisProvider(),
                )
            } catch (cancellation: CancellationException) {
                _uiState.update { it.copy(updatingStatusOrderId = null) }
                throw cancellation
            } catch (_: Exception) {
                ReceivedOrderStatusWriteResult.FAILURE
            }
            val stillShowsSameOrders = scope == context.ordersScope() && scope == loadedScope
            val succeeded = result == ReceivedOrderStatusWriteResult.SUCCESS
            if (succeeded && stillShowsSameOrders && _uiState.value.loadState == ReceivedOrdersLoadState.Loading) {
                acknowledgedStatusDuringLoad = orderId to status
            }
            _uiState.update { latest ->
                val loadState = latest.loadState
                val updatedLoadState = if (succeeded && stillShowsSameOrders && loadState is ReceivedOrdersLoadState.Loaded) {
                    loadState.copy(snapshot = loadState.snapshot.withProducerStatus(orderId, status))
                } else {
                    loadState
                }
                val failure = if (!succeeded && stillShowsSameOrders && feedbackGeneration == statusFeedbackGeneration) {
                    ReceivedOrderStatusWriteFailure(status, result)
                } else null
                latest.copy(loadState = updatedLoadState, updatingStatusOrderId = null, statusWriteFailure = failure)
            }
        }
    }

    private suspend fun loadIfNeeded(force: Boolean = false) {
        val window = context.window
        val scope = context.ordersScope()
        if (scope == null) {
            loadedScope = null
            acknowledgedStatusDuringLoad = null
            _uiState.update {
                it.copy(
                    isProducer = context.isProducer,
                    window = window,
                    loadState = ReceivedOrdersLoadState.Idle,
                    statusWriteFailure = null,
                )
            }
            return
        }
        if (!force && loadedScope == scope) return
        loadedScope = scope
        val generation = ++loadGeneration
        acknowledgedStatusDuringLoad = null
        _uiState.update {
            it.copy(
                isProducer = true,
                window = window,
                loadState = ReceivedOrdersLoadState.Loading,
                statusWriteFailure = null,
            )
        }
        runCatching {
            ordersRepository.receivedOrdersSnapshot(
                producerId = scope.producerId,
                weekKey = scope.weekKey,
                markUnreadAsRead = true,
            )
        }.fold(
            onSuccess = { snapshot ->
                if (loadGeneration != generation || context.ordersScope() != scope) return@fold
                val confirmed = acknowledgedStatusDuringLoad?.let { (orderId, status) ->
                    snapshot?.withProducerStatus(orderId, status)
                } ?: snapshot
                acknowledgedStatusDuringLoad = null
                _uiState.update {
                    it.copy(
                        loadState = if (
                            confirmed == null ||
                            (confirmed.byProductRows.isEmpty() && confirmed.byMemberGroups.isEmpty())
                        ) {
                            ReceivedOrdersLoadState.Empty
                        } else {
                            ReceivedOrdersLoadState.Loaded(confirmed)
                        },
                    )
                }
            },
            onFailure = { failure ->
                if (failure is CancellationException) throw failure
                if (loadGeneration != generation || context.ordersScope() != scope) return@fold
                loadedScope = null
                acknowledgedStatusDuringLoad = null
                _uiState.update { it.copy(loadState = ReceivedOrdersLoadState.Error) }
            },
        )
    }
}

class ReceivedOrdersViewModelFactory(
    private val ordersRepository: OrdersRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ReceivedOrdersViewModel::class.java)) {
            return ReceivedOrdersViewModel(ordersRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class ${modelClass.name}")
    }
}

fun resolveReceivedOrdersWindow(
    nowMillis: Long,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    shifts: List<ShiftAssignment>,
): ReceivedOrdersWindow {
    val zoneId = ZoneId.of("Europe/Madrid")
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val currentWeekKey = today.toIsoWeekKey()
    val weekStart = currentWeekKey.toIsoWeekStartDate() ?: today.with(DayOfWeek.MONDAY)
    val effectiveDeliveryDate = resolveReceivedOrdersDeliveryDate(
        currentWeekKey = currentWeekKey,
        defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
        deliveryCalendarOverrides = deliveryCalendarOverrides,
        shifts = shifts,
        fallbackWeekStart = weekStart,
        zoneId = zoneId,
    )
    val isConsultaPhase = !today.isBefore(weekStart) && !today.isAfter(effectiveDeliveryDate)
    return ReceivedOrdersWindow(
        isEnabled = isConsultaPhase,
        targetWeekKey = if (isConsultaPhase) weekStart.minusWeeks(1).toIsoWeekKey() else currentWeekKey,
    )
}

private fun resolveReceivedOrdersDeliveryDate(
    currentWeekKey: String,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    shifts: List<ShiftAssignment>,
    fallbackWeekStart: java.time.LocalDate,
    zoneId: ZoneId,
): java.time.LocalDate {
    val override = deliveryCalendarOverrides.firstOrNull { it.weekKey == currentWeekKey }
    if (override != null) {
        return Instant.ofEpochMilli(override.deliveryDateMillis).atZone(zoneId).toLocalDate()
    }
    val weekStart = currentWeekKey.toIsoWeekStartDate() ?: fallbackWeekStart
    return weekStart.plusDays((DayOfWeek.WEDNESDAY.value - DayOfWeek.MONDAY.value).toLong())
}
