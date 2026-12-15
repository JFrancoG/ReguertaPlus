package com.reguerta.user.presentation.orders

import com.reguerta.user.data.orders.InMemoryOrdersRepository
import com.reguerta.user.domain.orders.OrderSummaryGroup
import com.reguerta.user.domain.orders.OrderSummarySnapshot
import com.reguerta.user.domain.orders.OrdersRepository
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MyOrdersHistoryViewModelTest {
    private val context = MyOrdersHistoryContext(
        currentMemberId = "member",
        nowMillis = LocalDate.of(2026, 5, 25).atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant().toEpochMilli(),
    )

    @Test
    fun `retry restores historical weeks and the default order after the week index fails`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val storage = InMemoryOrdersRepository()
            val snapshot = summary("2026-W21")
            storage.setOrderHistoryWeekKeys("member", listOf("2026-W19", snapshot.weekKey))
            storage.setOrderSummary("member", snapshot)
            storage.forcedError = IllegalStateException("Week index read failed")
            val repository = RecordingHistoryRepository(storage)
            val viewModel = MyOrdersHistoryViewModel(repository)

            viewModel.appear(context)
            runCurrent()
            val failedState = viewModel.uiState.value
            assertEquals(MyOrdersHistoryLoadState.Error, failedState.loadState)
            assertEquals(snapshot.weekKey, failedState.selectedWeekKey)
            assertEquals(listOf(snapshot.weekKey), failedState.availableWeeks.map { it.weekKey })
            assertTrue(repository.summaryRequests.isEmpty())

            storage.forcedError = null
            val indexReadGate = CompletableDeferred<Unit>()
            repository.indexReadGate = indexReadGate
            viewModel.retry()
            runCurrent()
            viewModel.retry()
            runCurrent()
            val pendingLoadState = viewModel.uiState.value.loadState
            val pendingSummaryRequests = repository.summaryRequests.toList()
            indexReadGate.complete(Unit)
            runCurrent()

            assertEquals(MyOrdersHistoryLoadState.Loading, pendingLoadState)
            assertTrue(pendingSummaryRequests.isEmpty())
            val recoveredState = viewModel.uiState.value
            assertEquals(listOf("2026-W19", "2026-W20", "2026-W21"), recoveredState.availableWeeks.map { it.weekKey })
            assertEquals(snapshot.weekKey, recoveredState.selectedWeekKey)
            assertTrue(recoveredState.canGoPrevious)
            assertFalse(recoveredState.canGoNext)
            assertEquals(MyOrdersHistoryLoadState.Loaded(snapshot), recoveredState.loadState)
            assertEquals(listOf("member", "member"), repository.indexRequests)
            assertEquals(listOf("member" to snapshot.weekKey), repository.summaryRequests)
            assertTrue(storage.receivedStatusUpdateRequests().isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `retry after a summary failure reads the same selected week without reloading the index`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val storage = InMemoryOrdersRepository()
            val snapshot = summary("2026-W19")
            storage.setOrderHistoryWeekKeys("member", listOf(snapshot.weekKey, "2026-W21"))
            storage.setOrderSummary("member", snapshot)
            val repository = RecordingHistoryRepository(storage)
            val viewModel = MyOrdersHistoryViewModel(repository)

            viewModel.appear(context)
            runCurrent()
            storage.forcedError = IllegalStateException("Order summary read failed")
            viewModel.selectWeek(snapshot.weekKey)
            runCurrent()
            assertEquals(MyOrdersHistoryLoadState.Error, viewModel.uiState.value.loadState)

            storage.forcedError = null
            viewModel.retry()
            runCurrent()

            val recoveredState = viewModel.uiState.value
            assertEquals(snapshot.weekKey, recoveredState.selectedWeekKey)
            assertEquals(MyOrdersHistoryLoadState.Loaded(snapshot), recoveredState.loadState)
            assertEquals(listOf("member"), repository.indexRequests)
            assertEquals(
                listOf("member" to "2026-W21", "member" to snapshot.weekKey, "member" to snapshot.weekKey),
                repository.summaryRequests,
            )
            assertTrue(storage.receivedStatusUpdateRequests().isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun summary(weekKey: String) = OrderSummarySnapshot(
        weekKey = weekKey,
        groups = listOf(OrderSummaryGroup("producer", "Huerta Norte", emptyList(), 15.0)),
        total = 15.0,
    )

    private class RecordingHistoryRepository(
        private val storage: InMemoryOrdersRepository,
    ) : OrdersRepository by storage {
        var indexReadGate: CompletableDeferred<Unit>? = null
        val indexRequests = mutableListOf<String?>()
        val summaryRequests = mutableListOf<Pair<String?, String>>()

        override suspend fun orderHistoryWeekKeys(currentMemberId: String?): List<String> {
            indexRequests += currentMemberId
            indexReadGate?.await()
            return storage.orderHistoryWeekKeys(currentMemberId)
        }

        override suspend fun orderSummarySnapshot(currentMemberId: String?, weekKey: String): OrderSummarySnapshot? {
            summaryRequests += currentMemberId to weekKey
            return storage.orderSummarySnapshot(currentMemberId, weekKey)
        }
    }
}
