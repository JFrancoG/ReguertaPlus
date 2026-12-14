package com.reguerta.user.presentation.orders

import com.reguerta.user.domain.orders.OrdersRepository
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import com.reguerta.user.domain.orders.ReceivedOrderStatusWriteResult
import com.reguerta.user.domain.orders.ReceivedOrdersMemberGroup
import com.reguerta.user.domain.orders.ReceivedOrdersSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceivedOrdersStatusWriteFailureTest {
    @Test
    fun `closing a failed preparation preserves the order and permits an explicit retry`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            val received = viewModel.uiState.value.loadState

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            repository.results.send(ReceivedOrderStatusWriteResult.FAILURE)
            runCurrent()

            val failedState = viewModel.uiState.value
            val failure = requireNotNull(failedState.statusWriteFailure)
            assertEquals(ReceivedOrderProducerStatus.PREPARED, failure.targetStatus)
            assertEquals(ReceivedOrderStatusWriteResult.FAILURE, failure.result)
            assertEquals(received, failedState.loadState)
            assertNull(failedState.updatingStatusOrderId)

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            viewModel.dismissStatusWriteFailure(failure)
            runCurrent()
            assertNull(viewModel.uiState.value.statusWriteFailure)
            assertEquals(listOf(ReceivedOrderProducerStatus.PREPARED), repository.attempts)
            assertEquals(received, viewModel.uiState.value.loadState)

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            repository.results.send(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()
            val snapshot = (viewModel.uiState.value.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals(ReceivedOrderProducerStatus.PREPARED, snapshot.byMemberGroups.single().producerStatus)
            assertEquals(List(2) { ReceivedOrderProducerStatus.PREPARED }, repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a denied reversal keeps the prepared order and describes the attempted status`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.PREPARED)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            val prepared = viewModel.uiState.value.loadState

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.READ)
            repository.results.send(ReceivedOrderStatusWriteResult.PERMISSION_DENIED)
            runCurrent()

            val failedState = viewModel.uiState.value
            val failure = requireNotNull(failedState.statusWriteFailure)
            assertEquals(ReceivedOrderProducerStatus.READ, failure.targetStatus)
            assertEquals(ReceivedOrderStatusWriteResult.PERMISSION_DENIED, failure.result)
            assertEquals(prepared, failedState.loadState)
            assertNull(failedState.updatingStatusOrderId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a delayed failure from a closed visit does not appear on reentry`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            val received = viewModel.uiState.value.loadState

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()
            viewModel.leaveStatusFeedbackVisit()
            viewModel.appear(openPreparation())
            runCurrent()
            assertEquals("order", viewModel.uiState.value.updatingStatusOrderId)

            repository.results.send(ReceivedOrderStatusWriteResult.FAILURE)
            runCurrent()
            assertEquals(received, viewModel.uiState.value.loadState)
            assertNull(viewModel.uiState.value.statusWriteFailure)
            assertNull(viewModel.uiState.value.updatingStatusOrderId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a successful update does not replace the orders loaded for another week`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()

            viewModel.leaveStatusFeedbackVisit()
            viewModel.appear(openPreparation(nowMillis = 1_820_908_800_000L))
            runCurrent()
            assertEquals("2027-W36", viewModel.uiState.value.window.targetWeekKey)
            val nextWeek = viewModel.uiState.value.loadState as ReceivedOrdersLoadState.Loaded
            assertEquals("next-order", nextWeek.snapshot.byMemberGroups.single().orderId)

            repository.results.send(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()

            assertEquals(nextWeek, viewModel.uiState.value.loadState)
            assertNull(viewModel.uiState.value.updatingStatusOrderId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a successful update applies to the latest orders for the same week after reentry`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()

            repository.firstWeekTotal = 9.0
            viewModel.leaveStatusFeedbackVisit()
            viewModel.appear(openPreparation())
            viewModel.retry()
            runCurrent()
            repository.results.send(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()

            val snapshot = (viewModel.uiState.value.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals(9.0, snapshot.generalTotal, 0.0)
            assertEquals(ReceivedOrderProducerStatus.PREPARED, snapshot.byMemberGroups.single().producerStatus)
            assertNull(viewModel.uiState.value.statusWriteFailure)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a denied delivery keeps the order prepared and allows a retry`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.PREPARED)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            val prepared = viewModel.uiState.value.loadState

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.DELIVERED)
            repository.results.send(ReceivedOrderStatusWriteResult.PERMISSION_DENIED)
            runCurrent()

            val failure = requireNotNull(viewModel.uiState.value.statusWriteFailure)
            assertEquals(ReceivedOrderProducerStatus.DELIVERED, failure.targetStatus)
            assertEquals(ReceivedOrderStatusWriteResult.PERMISSION_DENIED, failure.result)
            assertEquals(prepared, viewModel.uiState.value.loadState)
            viewModel.dismissStatusWriteFailure(failure)

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.DELIVERED)
            repository.results.send(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.READ)
            runCurrent()

            val snapshot = (viewModel.uiState.value.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals(ReceivedOrderProducerStatus.DELIVERED, snapshot.byMemberGroups.single().producerStatus)
            assertEquals(List(2) { ReceivedOrderProducerStatus.DELIVERED }, repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a successful delivery wins over a same-week refresh started before confirmation`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.PREPARED)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.DELIVERED)
            runCurrent()
            val refresh = CompletableDeferred<Unit>()
            repository.readGate = refresh
            viewModel.retry()
            runCurrent()
            assertEquals(ReceivedOrdersLoadState.Loading, viewModel.uiState.value.loadState)

            repository.results.send(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()
            refresh.complete(Unit)
            runCurrent()

            val snapshot = (viewModel.uiState.value.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals(ReceivedOrderProducerStatus.DELIVERED, snapshot.byMemberGroups.single().producerStatus)
            assertNull(viewModel.uiState.value.statusWriteFailure)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a delivery completion does not update a new session for the same producer and week`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.PREPARED)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation())
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.DELIVERED)
            runCurrent()

            viewModel.appear(openPreparation().copy(sessionEpoch = 1L))
            runCurrent()
            repository.results.send(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()

            val snapshot = (viewModel.uiState.value.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals(ReceivedOrderProducerStatus.PREPARED, snapshot.byMemberGroups.single().producerStatus)
            assertNull(viewModel.uiState.value.statusWriteFailure)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun openPreparation(nowMillis: Long = 1_820_304_000_000L): ReceivedOrdersContext =
        ReceivedOrdersContext(producerId = "producer", isProducer = true, nowMillis = nowMillis)

    private class TestOrdersRepository(private val initialStatus: ReceivedOrderProducerStatus) : OrdersRepository {
        val results = Channel<ReceivedOrderStatusWriteResult>(Channel.UNLIMITED)
        val attempts = mutableListOf<ReceivedOrderProducerStatus>()
        var firstWeekTotal = 7.75
        var readGate: CompletableDeferred<Unit>? = null

        override suspend fun orderHistoryWeekKeys(currentMemberId: String?) = error("Unexpected history read")

        override suspend fun orderSummarySnapshot(currentMemberId: String?, weekKey: String) =
            error("Unexpected order summary")

        override suspend fun receivedOrdersHistoryWeekKeys(producerId: String?) = error("Unexpected history read")

        override suspend fun receivedOrdersSnapshot(
            producerId: String?,
            weekKey: String,
            markUnreadAsRead: Boolean,
        ): ReceivedOrdersSnapshot {
            check(producerId == "producer" && weekKey in setOf("2027-W35", "2027-W36") && markUnreadAsRead)
            readGate?.await()
            val isFirstWeek = weekKey == "2027-W35"
            val total = if (isFirstWeek) firstWeekTotal else 12.0
            return ReceivedOrdersSnapshot(
                byProductRows = emptyList(),
                byMemberGroups = listOf(
                    ReceivedOrdersMemberGroup(
                        id = "member",
                        orderId = if (isFirstWeek) "order" else "next-order",
                        consumerDisplayName = "Marta",
                        producerStatus = initialStatus,
                        lines = emptyList(),
                        total = total,
                    ),
                ),
                generalTotal = total,
            )
        }

        override suspend fun updateReceivedOrderProducerStatus(
            orderId: String,
            producerId: String,
            status: ReceivedOrderProducerStatus,
            nowMillis: Long,
        ): ReceivedOrderStatusWriteResult {
            check(orderId == "order" && producerId == "producer")
            attempts += status
            return results.receive()
        }
    }
}
