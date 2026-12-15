package com.reguerta.user.presentation.orders

import com.reguerta.user.data.orders.InMemoryOrdersRepository
import com.reguerta.user.domain.orders.OrdersRepository
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import com.reguerta.user.domain.orders.ReceivedOrdersMemberGroup
import com.reguerta.user.domain.orders.ReceivedOrdersSnapshot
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
class ReceivedOrdersHistoryViewModelTest {
    private val context = ReceivedOrdersHistoryContext(
        producerId = "producer",
        isProducer = true,
        nowMillis = LocalDate.of(2026, 5, 25).atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant().toEpochMilli(),
    )
    private val snapshot = ReceivedOrdersSnapshot(
        byProductRows = emptyList(),
        byMemberGroups = listOf(
            ReceivedOrdersMemberGroup(
                id = "member",
                orderId = "order",
                consumerDisplayName = "Marta",
                producerStatus = ReceivedOrderProducerStatus.UNREAD,
                lines = emptyList(),
                total = 15.0,
            ),
        ),
        generalTotal = 15.0,
    )

    @Test
    fun `retry replaces provisional weeks with the recovered history without changing order status`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val storage = InMemoryOrdersRepository()
            storage.setReceivedOrdersHistoryWeekKeys("producer", listOf("2025-W51", "2026-W21"))
            storage.setReceivedOrdersSnapshot("producer", "2026-W20", snapshot)
            storage.forcedError = IllegalStateException("Week index read failed")
            val repository = RecordingHistoryRepository(storage)
            val viewModel = ReceivedOrdersHistoryViewModel(repository)

            viewModel.appear(context)
            runCurrent()
            val failedState = viewModel.uiState.value
            assertEquals(ReceivedOrdersHistoryLoadState.Error, failedState.loadState)
            assertEquals("2026-W21", failedState.selectedWeekKey)
            assertEquals("2026-W01", failedState.availableWeeks.first().weekKey)
            assertTrue(repository.snapshotRequests.isEmpty())

            viewModel.selectPreviousWeek()
            runCurrent()
            val weekRequest = SnapshotRequest("producer", "2026-W20", false)
            assertEquals(ReceivedOrdersHistoryLoadState.Error, viewModel.uiState.value.loadState)
            assertEquals(listOf(weekRequest), repository.snapshotRequests)

            storage.forcedError = null
            val indexReadGate = CompletableDeferred<Unit>()
            repository.indexReadGate = indexReadGate
            viewModel.retry()
            runCurrent()
            viewModel.retry()
            runCurrent()
            val pendingState = viewModel.uiState.value
            val pendingSnapshotRequests = repository.snapshotRequests.toList()
            indexReadGate.complete(Unit)
            runCurrent()

            assertEquals(ReceivedOrdersHistoryLoadState.Loading, pendingState.loadState)
            assertEquals("2026-W20", pendingState.selectedWeekKey)
            assertEquals(listOf(weekRequest), pendingSnapshotRequests)
            val recoveredState = viewModel.uiState.value
            assertEquals("2025-W51", recoveredState.availableWeeks.first().weekKey)
            assertEquals("2026-W21", recoveredState.availableWeeks.last().weekKey)
            assertEquals("2026-W20", recoveredState.selectedWeekKey)
            assertTrue(recoveredState.canGoPrevious)
            assertTrue(recoveredState.canGoNext)
            assertEquals(ReceivedOrdersHistoryLoadState.Loaded(snapshot), recoveredState.loadState)
            assertEquals(listOf("producer", "producer"), repository.indexRequests)
            assertEquals(listOf(weekRequest, weekRequest), repository.snapshotRequests)
            assertTrue(storage.receivedStatusUpdateRequests().isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `retry after a snapshot failure stays on the selected week and keeps the order unread`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val storage = InMemoryOrdersRepository()
            storage.setReceivedOrdersHistoryWeekKeys("producer", listOf("2026-W19", "2026-W21"))
            storage.setReceivedOrdersSnapshot("producer", "2026-W19", snapshot)
            val repository = RecordingHistoryRepository(storage)
            val viewModel = ReceivedOrdersHistoryViewModel(repository)

            viewModel.appear(context)
            runCurrent()
            viewModel.selectTab(ReceivedOrdersHistoryTab.BY_MEMBER)
            storage.forcedError = IllegalStateException("Selected week read failed")
            viewModel.selectWeek("2026-W19")
            runCurrent()
            assertEquals(ReceivedOrdersHistoryLoadState.Error, viewModel.uiState.value.loadState)

            storage.forcedError = null
            viewModel.retry()
            runCurrent()

            val recoveredState = viewModel.uiState.value
            assertEquals("2026-W19", recoveredState.selectedWeekKey)
            assertEquals(ReceivedOrdersHistoryTab.BY_MEMBER, recoveredState.selectedTab)
            assertEquals(ReceivedOrdersHistoryLoadState.Loaded(snapshot), recoveredState.loadState)
            assertEquals(listOf("producer"), repository.indexRequests)
            assertEquals(
                listOf("2026-W21", "2026-W19", "2026-W19").map { SnapshotRequest("producer", it, false) },
                repository.snapshotRequests,
            )
            assertTrue(storage.receivedStatusUpdateRequests().isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `index retry uses the default week when the provisional week is outside the recovered bounds`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val storage = InMemoryOrdersRepository()
            storage.setReceivedOrdersHistoryWeekKeys("producer", listOf("2026-W19", "2026-W21"))
            storage.setReceivedOrdersSnapshot("producer", "2026-W21", snapshot)
            storage.forcedError = IllegalStateException("Week index read failed")
            val repository = RecordingHistoryRepository(storage)
            val viewModel = ReceivedOrdersHistoryViewModel(repository)

            viewModel.appear(context)
            runCurrent()
            viewModel.selectWeek("2026-W01")
            runCurrent()
            assertEquals("2026-W01", viewModel.uiState.value.selectedWeekKey)

            storage.forcedError = null
            viewModel.retry()
            runCurrent()

            val recoveredState = viewModel.uiState.value
            assertEquals("2026-W19", recoveredState.availableWeeks.first().weekKey)
            assertEquals("2026-W21", recoveredState.selectedWeekKey)
            assertFalse(recoveredState.canGoNext)
            assertEquals(ReceivedOrdersHistoryLoadState.Loaded(snapshot), recoveredState.loadState)
            assertEquals(
                listOf("2026-W01", "2026-W21").map { SnapshotRequest("producer", it, false) },
                repository.snapshotRequests,
            )
        } finally {
            Dispatchers.resetMain()
        }
    }

    private data class SnapshotRequest(
        val producerId: String?,
        val weekKey: String,
        val markUnreadAsRead: Boolean,
    )

    private class RecordingHistoryRepository(
        private val storage: InMemoryOrdersRepository,
    ) : OrdersRepository by storage {
        var indexReadGate: CompletableDeferred<Unit>? = null
        val indexRequests = mutableListOf<String?>()
        val snapshotRequests = mutableListOf<SnapshotRequest>()

        override suspend fun receivedOrdersHistoryWeekKeys(producerId: String?): List<String> {
            indexRequests += producerId
            indexReadGate?.await()
            return storage.receivedOrdersHistoryWeekKeys(producerId)
        }

        override suspend fun receivedOrdersSnapshot(
            producerId: String?,
            weekKey: String,
            markUnreadAsRead: Boolean,
        ): ReceivedOrdersSnapshot? {
            snapshotRequests += SnapshotRequest(producerId, weekKey, markUnreadAsRead)
            return storage.receivedOrdersSnapshot(producerId, weekKey, markUnreadAsRead)
        }
    }
}
