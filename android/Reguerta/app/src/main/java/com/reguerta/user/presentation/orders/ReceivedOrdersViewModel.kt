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

data class ReceivedOrderStatusWriteFailure(
    val targetStatus: ReceivedOrderProducerStatus,
    val result: ReceivedOrderStatusWriteResult,
    internal val visit: Any,
)

class ReceivedOrdersViewModel(
    private val ordersRepository: OrdersRepository,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReceivedOrdersUiState())
    val uiState: StateFlow<ReceivedOrdersUiState> = _uiState.asStateFlow()

    private var context = ReceivedOrdersContext()
    private var activeVisit: Any? = null
    private var loadGeneration = 0L
    private var loadedTaskId: Triple<String?, String, Long>? = null
    private val statusWritesByTaskId = mutableMapOf<Triple<String?, String, Long>, String>()
    private var acknowledgedStatusDuringLoad: Pair<String, ReceivedOrderProducerStatus>? = null

    fun appear(context: ReceivedOrdersContext, visit: Any) {
        activeVisit?.let(::disappear)
        this.context = context
        activeVisit = visit
        viewModelScope.launch {
            loadIfNeeded(visit)
        }
    }

    fun disappear(visit: Any) {
        if (activeVisit !== visit) return
        activeVisit = null
        val state = _uiState.value
        if (state.loadState == ReceivedOrdersLoadState.Loading) {
            loadedTaskId = null
            acknowledgedStatusDuringLoad = null
        }
        _uiState.update { it.copy(updatingStatusOrderId = null, statusWriteFailure = null) }
    }

    fun selectTab(tab: ReceivedOrdersRouteTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun retry() {
        val visit = activeVisit ?: return
        viewModelScope.launch {
            loadIfNeeded(visit, force = true)
        }
    }

    fun dismissStatusWriteFailure(failure: ReceivedOrderStatusWriteFailure) {
        _uiState.update { state ->
            if (state.statusWriteFailure === failure) state.copy(statusWriteFailure = null) else state
        }
    }

    fun updateProducerStatus(orderId: String, status: ReceivedOrderProducerStatus) {
        val visit = activeVisit ?: return
        val state = _uiState.value
        if (state.statusWriteFailure != null) return
        val producerId = context.producerId?.takeIf(String::isNotBlank) ?: return
        val window = context.window
        if (!context.isProducer || !window.isEnabled) return
        val taskId = Triple(context.producerId, window.targetWeekKey, context.sessionEpoch)
        if (taskId != loadedTaskId || statusWritesByTaskId.containsKey(taskId)) return
        val currentSnapshot = (state.loadState as? ReceivedOrdersLoadState.Loaded)?.snapshot ?: return
        val group = currentSnapshot.byMemberGroups.firstOrNull { it.orderId == orderId } ?: return
        if (status !in group.producerStatus.preparationTargets) return

        statusWritesByTaskId[taskId] = orderId
        _uiState.update { it.copy(updatingStatusOrderId = orderId) }
        viewModelScope.launch {
            val result = try {
                ordersRepository.updateReceivedOrderProducerStatus(
                    orderId = orderId,
                    producerId = producerId,
                    status = status,
                    nowMillis = nowMillisProvider(),
                )
            } catch (cancellation: CancellationException) {
                if (loadedTaskId == taskId) {
                    _uiState.update { it.copy(updatingStatusOrderId = null) }
                }
                throw cancellation
            } catch (_: Exception) {
                ReceivedOrderStatusWriteResult.FAILURE
            } finally {
                statusWritesByTaskId.remove(taskId)
            }
            if (loadedTaskId != taskId) return@launch
            if (result == ReceivedOrderStatusWriteResult.SUCCESS && _uiState.value.loadState == ReceivedOrdersLoadState.Loading) {
                acknowledgedStatusDuringLoad = orderId to status
            }
            _uiState.update { state ->
                val latest = state.loadState as? ReceivedOrdersLoadState.Loaded
                val loadState = if (result == ReceivedOrderStatusWriteResult.SUCCESS && latest != null) {
                    ReceivedOrdersLoadState.Loaded(latest.snapshot.withProducerStatus(orderId, status))
                } else state.loadState
                // A re-opened route keeps a successful update, but only the original visit can show the error.
                val failure = if (result != ReceivedOrderStatusWriteResult.SUCCESS && activeVisit === visit) {
                    ReceivedOrderStatusWriteFailure(status, result, visit)
                } else null
                state.copy(loadState = loadState, updatingStatusOrderId = null, statusWriteFailure = failure)
            }
        }
    }

    private suspend fun loadIfNeeded(visit: Any, force: Boolean = false) {
        if (activeVisit !== visit) return
        val window = context.window
        if (!context.isProducer || !window.isEnabled) {
            loadedTaskId = null
            _uiState.update {
                it.copy(
                    isProducer = context.isProducer,
                    window = window,
                    loadState = ReceivedOrdersLoadState.Idle,
                    updatingStatusOrderId = null,
                    statusWriteFailure = null,
                )
            }
            return
        }
        val taskId = Triple(context.producerId, window.targetWeekKey, context.sessionEpoch)
        if (!force && loadedTaskId == taskId) {
            _uiState.update { it.copy(updatingStatusOrderId = statusWritesByTaskId[taskId]) }
            return
        }
        loadedTaskId = taskId
        val generation = ++loadGeneration
        acknowledgedStatusDuringLoad = null
        _uiState.update {
            it.copy(
                isProducer = true,
                window = window,
                loadState = ReceivedOrdersLoadState.Loading,
                updatingStatusOrderId = statusWritesByTaskId[taskId],
                statusWriteFailure = null,
            )
        }
        runCatching {
            ordersRepository.receivedOrdersSnapshot(
                producerId = context.producerId,
                weekKey = window.targetWeekKey,
                markUnreadAsRead = true,
            )
        }.fold(
            onSuccess = { snapshot ->
                if (activeVisit !== visit || loadGeneration != generation) return@fold
                val latest = acknowledgedStatusDuringLoad?.let { (orderId, status) ->
                    snapshot?.withProducerStatus(orderId, status)
                } ?: snapshot
                acknowledgedStatusDuringLoad = null
                _uiState.update {
                    it.copy(
                        loadState = if (
                            latest == null ||
                            (latest.byProductRows.isEmpty() && latest.byMemberGroups.isEmpty())
                        ) {
                            ReceivedOrdersLoadState.Empty
                        } else {
                            ReceivedOrdersLoadState.Loaded(latest)
                        },
                    )
                }
            },
            onFailure = { failure ->
                if (failure is CancellationException) throw failure
                if (activeVisit !== visit || loadGeneration != generation) return@fold
                loadedTaskId = null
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
