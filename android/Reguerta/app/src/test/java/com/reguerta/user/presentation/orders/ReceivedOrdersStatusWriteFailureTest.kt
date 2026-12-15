package com.reguerta.user.presentation.orders

import com.reguerta.user.domain.orders.OrdersRepository
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import com.reguerta.user.domain.orders.ReceivedOrderStatusWriteResult
import com.reguerta.user.domain.orders.ReceivedOrdersMemberGroup
import com.reguerta.user.domain.orders.ReceivedOrdersSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceivedOrdersStatusWriteFailureTest {
    @Test
    fun `a failed preparation leaves the received order and dismissing only clears the failure`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            val visit = Any()
            viewModel.appear(openPreparation(), visit)
            runCurrent()
            val received = viewModel.uiState.value.loadState

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()
            repository.result.complete(ReceivedOrderStatusWriteResult.FAILURE)
            runCurrent()

            val failedState = viewModel.uiState.value
            assertEquals(received, failedState.loadState)
            assertNull(failedState.updatingStatusOrderId)
            val failure = requireNotNull(failedState.statusWriteFailure)
            assertEquals(ReceivedOrderProducerStatus.PREPARED, failure.targetStatus)
            assertEquals(ReceivedOrderStatusWriteResult.FAILURE, failure.result)

            viewModel.dismissStatusWriteFailure(failure)
            runCurrent()
            assertNull(viewModel.uiState.value.statusWriteFailure)
            assertEquals(received, viewModel.uiState.value.loadState)
            assertEquals(listOf(ReceivedOrderProducerStatus.PREPARED), repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a denied reversal preserves the prepared order and reports the requested received state`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.PREPARED)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation(), Any())
            runCurrent()
            val prepared = viewModel.uiState.value.loadState

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.READ)
            runCurrent()
            repository.result.complete(ReceivedOrderStatusWriteResult.PERMISSION_DENIED)
            runCurrent()

            val failedState = viewModel.uiState.value
            assertEquals(prepared, failedState.loadState)
            assertNull(failedState.updatingStatusOrderId)
            val failure = requireNotNull(failedState.statusWriteFailure)
            assertEquals(ReceivedOrderProducerStatus.READ, failure.targetStatus)
            assertEquals(ReceivedOrderStatusWriteResult.PERMISSION_DENIED, failure.result)
            assertEquals(listOf(ReceivedOrderProducerStatus.READ), repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a denied delivery preserves the prepared order and reports the attempted delivery`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.PREPARED)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation(), Any())
            runCurrent()
            val prepared = viewModel.uiState.value.loadState

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.DELIVERED)
            runCurrent()
            repository.result.complete(ReceivedOrderStatusWriteResult.PERMISSION_DENIED)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(prepared, state.loadState)
            assertNull(state.updatingStatusOrderId)
            val failure = requireNotNull(state.statusWriteFailure)
            assertEquals(ReceivedOrderProducerStatus.DELIVERED, failure.targetStatus)
            assertEquals(ReceivedOrderStatusWriteResult.PERMISSION_DENIED, failure.result)
            assertEquals(listOf(ReceivedOrderProducerStatus.DELIVERED), repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `delivery completion rejects a stale request to return to received`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.PREPARED)
            val viewModel = ReceivedOrdersViewModel(repository)
            viewModel.appear(openPreparation(), Any())
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.DELIVERED)
            runCurrent()
            repository.result.complete(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()

            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.READ)
            runCurrent()

            val state = viewModel.uiState.value
            val snapshot = (state.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals(ReceivedOrderProducerStatus.DELIVERED, snapshot.byMemberGroups.single().producerStatus)
            assertEquals(listOf(ReceivedOrderProducerStatus.DELIVERED), repository.attempts)
            assertNull(state.statusWriteFailure)
            assertNull(state.updatingStatusOrderId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a write failure from a closed visit cannot appear after returning to the same order`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            val firstVisit = Any()
            viewModel.appear(openPreparation(), firstVisit)
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()
            assertEquals("order", viewModel.uiState.value.updatingStatusOrderId)
            assertEquals(listOf(ReceivedOrderProducerStatus.PREPARED), repository.attempts)

            viewModel.disappear(firstVisit)
            viewModel.appear(openPreparation(), Any())
            runCurrent()
            val reopened = viewModel.uiState.value
            assertNotNull(reopened.loadState as? ReceivedOrdersLoadState.Loaded)
            assertEquals("order", reopened.updatingStatusOrderId)
            assertEquals(1, repository.reads)
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()
            assertEquals(listOf(ReceivedOrderProducerStatus.PREPARED), repository.attempts)
            repository.result.complete(ReceivedOrderStatusWriteResult.FAILURE)
            runCurrent()

            assertEquals(reopened.copy(updatingStatusOrderId = null), viewModel.uiState.value)
            assertNull(viewModel.uiState.value.statusWriteFailure)
            assertNull(viewModel.uiState.value.updatingStatusOrderId)
            assertEquals(listOf(ReceivedOrderProducerStatus.PREPARED), repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a successful acknowledgement still updates the same order after leaving and returning`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            val firstVisit = Any()
            viewModel.appear(openPreparation(), firstVisit)
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()
            viewModel.disappear(firstVisit)
            viewModel.appear(openPreparation(), Any())
            runCurrent()

            repository.result.complete(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()

            val state = viewModel.uiState.value
            val snapshot = (state.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals(ReceivedOrderProducerStatus.PREPARED, snapshot.byMemberGroups.single().producerStatus)
            assertNull(state.statusWriteFailure)
            assertNull(state.updatingStatusOrderId)
            assertEquals(1, repository.reads)
            assertEquals(listOf(ReceivedOrderProducerStatus.PREPARED), repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a successful acknowledgement during reload wins over an older snapshot for the same week`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = TestOrdersRepository(ReceivedOrderProducerStatus.READ)
            val viewModel = ReceivedOrdersViewModel(repository)
            val context = openPreparation()
            viewModel.appear(context, Any())
            runCurrent()
            viewModel.updateProducerStatus("order", ReceivedOrderProducerStatus.PREPARED)
            runCurrent()

            viewModel.appear(context.copy(nowMillis = context.nowMillis + 604_800_000L), Any())
            runCurrent()
            val olderRead = CompletableDeferred<Unit>()
            repository.readGate = olderRead
            viewModel.appear(context, Any())
            runCurrent()
            assertEquals(ReceivedOrdersLoadState.Loading, viewModel.uiState.value.loadState)
            assertEquals("order", viewModel.uiState.value.updatingStatusOrderId)

            repository.result.complete(ReceivedOrderStatusWriteResult.SUCCESS)
            runCurrent()
            olderRead.complete(Unit)
            runCurrent()

            val state = viewModel.uiState.value
            val snapshot = (state.loadState as ReceivedOrdersLoadState.Loaded).snapshot
            assertEquals("2027-W35", state.window.targetWeekKey)
            assertEquals(ReceivedOrderProducerStatus.PREPARED, snapshot.byMemberGroups.single().producerStatus)
            assertNull(state.statusWriteFailure)
            assertNull(state.updatingStatusOrderId)
            assertEquals(3, repository.reads)
            assertEquals(listOf(ReceivedOrderProducerStatus.PREPARED), repository.attempts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun openPreparation(): ReceivedOrdersContext =
        ReceivedOrdersContext(producerId = "producer", isProducer = true, nowMillis = 1_820_304_000_000L)

    private class TestOrdersRepository(private val initialStatus: ReceivedOrderProducerStatus) : OrdersRepository {
        val result = CompletableDeferred<ReceivedOrderStatusWriteResult>()
        val attempts = mutableListOf<ReceivedOrderProducerStatus>()
        var readGate: CompletableDeferred<Unit>? = null
        var reads = 0
            private set

        override suspend fun orderHistoryWeekKeys(currentMemberId: String?) = error("Unexpected history read")
        override suspend fun orderSummarySnapshot(currentMemberId: String?, weekKey: String) = error("Unexpected order summary")
        override suspend fun receivedOrdersHistoryWeekKeys(producerId: String?) = error("Unexpected history read")

        override suspend fun receivedOrdersSnapshot(
            producerId: String?,
            weekKey: String,
            markUnreadAsRead: Boolean,
        ): ReceivedOrdersSnapshot {
            check(producerId == "producer" && weekKey in setOf("2027-W35", "2027-W36") && markUnreadAsRead)
            reads++
            readGate?.await()
            return ReceivedOrdersSnapshot(
                byProductRows = emptyList(),
                byMemberGroups = listOf(
                    ReceivedOrdersMemberGroup(
                        id = "member",
                        orderId = "order",
                        consumerDisplayName = "Marta",
                        producerStatus = initialStatus,
                        lines = emptyList(),
                        total = 7.75,
                    ),
                ),
                generalTotal = 7.75,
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
            return result.await()
        }
    }
}
