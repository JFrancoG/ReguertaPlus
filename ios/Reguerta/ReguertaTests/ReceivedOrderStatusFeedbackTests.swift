import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ReceivedOrderStatusFeedbackTests {
    @Test(arguments: [
        (ProducerOrderStatus.read, ProducerOrderStatus.prepared, ReceivedOrderStatusWriteResult.permissionDenied),
        (ProducerOrderStatus.prepared, ProducerOrderStatus.read, ReceivedOrderStatusWriteResult.failure),
        (ProducerOrderStatus.prepared, ProducerOrderStatus.delivered, ReceivedOrderStatusWriteResult.permissionDenied),
        (ProducerOrderStatus.prepared, ProducerOrderStatus.delivered, ReceivedOrderStatusWriteResult.failure)
    ])
    func receivedOrdersViewModelKeepsStateAfterDismissingStatusFailure(
        initialStatus: ProducerOrderStatus,
        attemptedStatus: ProducerOrderStatus,
        result: ReceivedOrderStatusWriteResult
    ) async throws {
        let repository = InMemoryOrdersRepository()
        await repository.setReceivedOrdersSnapshot(
            receivedOrdersSnapshot(status: initialStatus),
            producerId: "producer_even",
            weekKey: "2026-W19"
        )
        await repository.setUpdateResult(result, forOrderId: "order_1")
        let viewModel = makeReceivedOrdersViewModel(repository: repository)
        await viewModel.appear(
            context: receivedOrdersContext(
                currentMember: producer(id: "producer_even", parity: .even),
                nowMillis: testMillis(year: 2026, month: 5, day: 11)
            )
        )

        await viewModel.updateProducerStatus(orderId: "order_1", status: attemptedStatus)

        guard case .loaded(let loadedSnapshot) = viewModel.loadState else {
            Issue.record("Expected loaded received orders snapshot")
            return
        }
        #expect(loadedSnapshot.byMemberGroups.first?.producerStatus == initialStatus)
        #expect(viewModel.updatingStatusOrderId == nil)
        let feedback = try #require(viewModel.statusWriteFeedback)
        #expect(feedback.attemptedStatus == attemptedStatus)
        #expect(feedback.result == result)
        await viewModel.updateProducerStatus(orderId: "order_1", status: attemptedStatus)
        #expect(viewModel.statusWriteFeedback == feedback)
        #expect(await repository.receivedStatusUpdates().map(\.status) == [attemptedStatus])
        viewModel.dismissStatusWriteFeedback(id: feedback.id + 1)
        #expect(viewModel.statusWriteFeedback == feedback)
        viewModel.dismissStatusWriteFeedback(id: feedback.id)
        #expect(viewModel.statusWriteFeedback == nil)
        #expect(await repository.receivedStatusUpdates().map(\.status) == [attemptedStatus])
        await viewModel.updateProducerStatus(orderId: "order_1", status: attemptedStatus)
        #expect(await repository.receivedStatusUpdates().map(\.status) == [attemptedStatus, attemptedStatus])
    }

    @Test func deliveredOrderRejectsStalePreparationActions() async {
        let repository = InMemoryOrdersRepository()
        await repository.setReceivedOrdersSnapshot(
            receivedOrdersSnapshot(status: .prepared),
            producerId: "producer_even",
            weekKey: "2026-W19"
        )
        let viewModel = makeReceivedOrdersViewModel(repository: repository)
        await viewModel.appear(
            context: receivedOrdersContext(
                currentMember: producer(id: "producer_even", parity: .even),
                nowMillis: testMillis(year: 2026, month: 5, day: 11)
            )
        )

        await viewModel.updateProducerStatus(orderId: "order_1", status: .delivered)
        await viewModel.updateProducerStatus(orderId: "order_1", status: .read)

        guard case .loaded(let snapshot) = viewModel.loadState else {
            Issue.record("Expected the delivered order to remain loaded")
            return
        }
        #expect(snapshot.byMemberGroups.first?.producerStatus == .delivered)
        #expect(await repository.receivedStatusUpdates().map(\.status) == [.delivered])
        #expect(viewModel.updatingStatusOrderId == nil)
        #expect(viewModel.statusWriteFeedback == nil)
    }

    @Test(arguments: [ProducerOrderStatus.unread, .read])
    func deliveryRequiresPreparation(initialStatus: ProducerOrderStatus) async {
        let repository = InMemoryOrdersRepository()
        await repository.setReceivedOrdersSnapshot(
            receivedOrdersSnapshot(status: initialStatus),
            producerId: "producer_even",
            weekKey: "2026-W19"
        )
        let viewModel = makeReceivedOrdersViewModel(repository: repository)
        await viewModel.appear(
            context: receivedOrdersContext(
                currentMember: producer(id: "producer_even", parity: .even),
                nowMillis: testMillis(year: 2026, month: 5, day: 11)
            )
        )

        await viewModel.updateProducerStatus(orderId: "order_1", status: .delivered)

        #expect(await repository.receivedStatusUpdates().isEmpty)
        #expect(viewModel.statusWriteFeedback == nil)
    }

    @Test func leavingReceivedOrdersSuppressesAnOldFailureAfterReentry() async throws {
        let currentMember = producer(id: "producer_status_exit", parity: .even)
        let repository = EnvironmentSwitchOrdersRepository(
            blockedCalls: [.updateReceivedOrderProducerStatus(.develop)],
            receivedSnapshots: [.develop: receivedOrdersSnapshot(status: .read)]
        )
        let session = ownerCleanupOrdersSession(for: currentMember)
        let nowMillis = testMillis(year: 2026, month: 5, day: 11)
        let context = receivedOrdersContext(currentMember: currentMember, nowMillis: nowMillis)
        let viewModel = ReceivedOrdersRouteViewModel(
            sessionViewModel: ownerCleanupOrdersSessionViewModel(session: session),
            ordersRepository: repository,
            nowMillisProvider: { nowMillis }
        )
        await viewModel.appear(context: context)
        let statusWrite = Task { await viewModel.updateProducerStatus(orderId: "order_1", status: .prepared) }
        defer { repository.cancelAll() }
        try await repository.waitForCallCount(2)

        viewModel.leaveStatusWriteFeedbackRoute()
        await viewModel.appear(context: context)
        repository.cancelAll()
        await statusWrite.value

        #expect(viewModel.updatingStatusOrderId == nil)
        #expect(viewModel.statusWriteFeedback == nil)
        #expect(await repository.recordedCalls() == [
            .receivedOrdersSnapshot(.develop), .updateReceivedOrderProducerStatus(.develop)
        ])
    }
}
