import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ReguertaReceivedOrdersHistoryViewModelTests {
    @Test func receivedOrdersHistoryPresentationUsesTheActiveEnglishLocale() throws {
        let option = try #require(
            orderHistoryWeekOption(
                weekKey: "2026-W27",
                locale: Locale(identifier: "en")
            )
        )
        let presentation = orderHistoryWeekPresentation(
            option,
            locale: Locale(identifier: "en"),
            weekLabel: "Week",
            shortWeekLabel: "Wk"
        )

        #expect(presentation.title == "2026 Week 27")
        #expect(presentation.pickerLabel == "Jun 29 - Jul 5 · 2026 Wk 27")
        #expect(presentation.rangeLabel == "Jun 29 - Jul 5")
    }

    @Test func receivedOrdersHistorySelectsPreviousIsoWeekAndExposesDateRange() async {
        let repository = InMemoryOrdersRepository()
        await repository.setReceivedOrdersHistoryWeekKeys(["2026-W21"], forProducerId: "producer_even")
        await repository.setReceivedOrdersSnapshot(
            receivedOrdersSnapshot(status: .read),
            producerId: "producer_even",
            weekKey: "2026-W21"
        )
        let viewModel = makeReceivedOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: receivedOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 5, day: 25))
        )

        #expect(viewModel.selectedWeekKey == "2026-W21")
        #expect(viewModel.selectedWeek?.rangeLabel == "18 may - 24 may")
        #expect(viewModel.selectedWeek?.title == "2026 Semana 21")
        #expect(viewModel.selectedWeek?.pickerLabel == "18 may - 24 may · 2026 Sem 21")
        guard case .loaded(let snapshot) = viewModel.loadState else {
            Issue.record("Expected received orders history to load")
            return
        }
        #expect(snapshot.byProductRows.first?.productName == "Tomates")
    }

    @Test func receivedOrdersHistoryBuildsContinuousRangeAndShowsIntermediateEmptyWeek() async {
        let repository = InMemoryOrdersRepository()
        await repository.setReceivedOrdersHistoryWeekKeys(["2026-W19", "2026-W21"], forProducerId: "producer_even")
        await repository.setReceivedOrdersSnapshot(
            receivedOrdersSnapshot(status: .read),
            producerId: "producer_even",
            weekKey: "2026-W19"
        )
        await repository.setReceivedOrdersSnapshot(
            receivedOrdersSnapshot(status: .prepared),
            producerId: "producer_even",
            weekKey: "2026-W21"
        )
        let viewModel = makeReceivedOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: receivedOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 5, day: 18))
        )

        #expect(viewModel.availableWeeks.map(\.weekKey) == ["2026-W19", "2026-W20", "2026-W21"])
        #expect(viewModel.selectedWeekKey == "2026-W20")
        #expect(viewModel.canGoPrevious)
        #expect(viewModel.canGoNext)
        #expect(viewModel.loadState == .empty)

        await viewModel.selectPreviousWeek()
        #expect(viewModel.selectedWeekKey == "2026-W19")
        #expect(viewModel.selectedWeek?.rangeLabel == "4 may - 10 may")
        #expect(!viewModel.canGoPrevious)
        guard case .loaded(let firstSnapshot) = viewModel.loadState else {
            Issue.record("Expected first bounded received order to load")
            return
        }
        #expect(firstSnapshot.byMemberGroups.first?.producerStatus == .read)

        await viewModel.selectNextWeek()
        await viewModel.selectNextWeek()
        #expect(viewModel.selectedWeekKey == "2026-W21")
        #expect(!viewModel.canGoNext)
    }

    @Test func receivedOrdersHistoryDoesNotUseGlobalOrderFallbackWhenProducerHasNoOrders() async {
        let repository = InMemoryOrdersRepository()
        await repository.setOldestOrderHistoryWeekKey("2025-W01")
        let viewModel = makeReceivedOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: receivedOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 7, day: 11))
        )

        #expect(viewModel.availableWeeks.first?.weekKey == "2026-W01")
        #expect(viewModel.availableWeeks.last?.weekKey == "2026-W27")
        #expect(viewModel.selectedWeekKey == "2026-W27")
        #expect(viewModel.canGoPrevious)
        #expect(!viewModel.canGoNext)
        #expect(viewModel.loadState == .empty)

        await viewModel.selectPreviousWeek()
        #expect(viewModel.selectedWeekKey == "2026-W26")
        #expect(viewModel.loadState == .empty)

        await repository.setOldestOrderHistoryWeekKey("2026-W01")
        await viewModel.loadHistoryIfNeeded(force: true)
        #expect(viewModel.availableWeeks.first?.weekKey == "2026-W01")
        #expect(viewModel.availableWeeks.last?.weekKey == "2026-W27")
    }

    @Test func receivedOrdersHistoryRetryRestoresWeeksAndKeepsAValidProvisionalSelection() async {
        let repository = InMemoryOrdersRepository()
        let snapshot = receivedOrdersSnapshot(status: .unread)
        await repository.setReceivedOrdersHistoryWeekKeys(["2025-W52"], forProducerId: "producer_even")
        await repository.setReceivedOrdersSnapshot(snapshot, producerId: "producer_even", weekKey: "2026-W01")
        await repository.setReceivedOrdersError(InMemoryOrdersRepositoryError.forcedFailure)
        let viewModel = makeReceivedOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: receivedOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 1, day: 12))
        )

        #expect(viewModel.loadState == .error)
        #expect(viewModel.availableWeeks.map(\.weekKey) == ["2026-W01", "2026-W02"])

        await viewModel.selectPreviousWeek()
        #expect(viewModel.selectedWeekKey == "2026-W01")

        await repository.setReceivedOrdersError(nil)
        await viewModel.retry()

        #expect(viewModel.availableWeeks.map(\.weekKey) == ["2025-W52", "2026-W01", "2026-W02"])
        #expect(viewModel.selectedWeekKey == "2026-W01")
        #expect(viewModel.canGoPrevious)
        #expect(viewModel.loadState == .loaded(snapshot))
        #expect(await repository.receivedStatusUpdates().isEmpty)
    }

    @Test func receivedOrdersHistoryRetryUsesDefaultWhenProvisionalSelectionIsOutsideRecoveredRange() async {
        let repository = InMemoryOrdersRepository()
        await repository.setReceivedOrdersHistoryWeekKeys(["2026-W02"], forProducerId: "producer_even")
        await repository.setReceivedOrdersError(InMemoryOrdersRepositoryError.forcedFailure)
        let viewModel = makeReceivedOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: receivedOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 1, day: 12))
        )
        await viewModel.selectPreviousWeek()
        #expect(viewModel.selectedWeekKey == "2026-W01")

        await repository.setReceivedOrdersError(nil)
        await viewModel.retry()

        #expect(viewModel.availableWeeks.map(\.weekKey) == ["2026-W02"])
        #expect(viewModel.selectedWeekKey == "2026-W02")
        #expect(viewModel.loadState == .empty)
    }

    @Test func receivedOrdersHistoryRetryKeepsSelectedWeekAndDoesNotWriteStatus() async {
        let repository = InMemoryOrdersRepository()
        let snapshot = receivedOrdersSnapshot(status: .unread)
        await repository.setReceivedOrdersSnapshot(snapshot, producerId: "producer_even", weekKey: "2026-W20")
        let viewModel = makeReceivedOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: receivedOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 5, day: 25))
        )
        await repository.setReceivedOrdersError(InMemoryOrdersRepositoryError.forcedFailure)
        await viewModel.selectPreviousWeek()

        #expect(viewModel.selectedWeekKey == "2026-W20")
        #expect(viewModel.loadState == .error)

        await repository.setReceivedOrdersError(nil)
        await viewModel.retry()

        #expect(viewModel.selectedWeekKey == "2026-W20")
        #expect(viewModel.loadState == .loaded(snapshot))
        #expect(await repository.receivedStatusUpdates().isEmpty)
    }

    @Test func receivedOrdersHistoryIgnoresRetryDuringAnInFlightWeekIndexLoad() async throws {
        let snapshot = receivedOrdersSnapshot(status: .unread)
        let repository = EnvironmentSwitchOrdersRepository(
            cancellationDeferredOneShotCalls: [.receivedOrdersHistoryWeekKeys(.develop)],
            receivedSnapshots: [.develop: snapshot]
        )
        let currentProducer = producer(id: "producer_even", parity: .even)
        let sessionViewModel = makeOrdersSessionViewModel(currentMember: currentProducer)
        let viewModel = ReceivedOrdersHistoryRouteViewModel(
            sessionViewModel: sessionViewModel,
            ordersRepository: repository
        )
        let context = receivedOrdersHistoryContext(
            nowMillis: testMillis(year: 2026, month: 5, day: 25),
            currentMember: currentProducer
        )
        let indexLoad = Task {
            await viewModel.appear(context: context)
        }
        defer {
            indexLoad.cancel()
            repository.cancelAll()
        }

        try await repository.waitForCallCount(1)
        await viewModel.retry()

        #expect(viewModel.loadState == .loading)

        await repository.resume(.receivedOrdersHistoryWeekKeys(.develop))
        await indexLoad.value

        #expect(viewModel.loadState == .loaded(snapshot))
        #expect(
            await repository.recordedCalls() == [
                .receivedOrdersHistoryWeekKeys(.develop),
                .receivedOrdersHistorySnapshot(.develop)
            ]
        )
    }

    @Test func receivedOrdersHistoryKeepsOneEnvironmentWhenAnObsoleteWeekLoadCompletesLate() async throws {
        let repository = EnvironmentSwitchOrdersRepository(
            blockedCalls: [.receivedOrdersHistoryWeekKeys(.develop)],
            receivedSnapshots: [
                .develop: receivedOrdersSnapshot(status: .unread),
                .production: receivedOrdersSnapshot(status: .prepared)
            ]
        )
        let currentProducer = producer(id: "producer_even", parity: .even)
        let sessionViewModel = makeOrdersSessionViewModel(currentMember: currentProducer)
        let viewModel = ReceivedOrdersHistoryRouteViewModel(
            sessionViewModel: sessionViewModel,
            ordersRepository: repository
        )
        let obsoleteOperation = Task {
            await viewModel.appear(
                context: receivedOrdersHistoryContext(
                    nowMillis: testMillis(year: 2026, month: 5, day: 18),
                    currentMember: currentProducer,
                    environment: .develop
                )
            )
        }
        defer { obsoleteOperation.cancel() }

        try await repository.waitForCallCount(1)
        authorizeOrdersSession(sessionViewModel, currentMember: currentProducer, environment: .production)
        await viewModel.appear(
            context: receivedOrdersHistoryContext(
                nowMillis: testMillis(year: 2026, month: 5, day: 25),
                currentMember: currentProducer,
                environment: .production
            )
        )
        await repository.resume(.receivedOrdersHistoryWeekKeys(.develop))
        await obsoleteOperation.value

        guard case .loaded(let snapshot) = viewModel.loadState else {
            Issue.record("Expected the production received-order history snapshot to remain loaded")
            return
        }
        #expect(snapshot.byMemberGroups.first?.producerStatus == .prepared)
        #expect(
            await repository.recordedCalls() == [
                .receivedOrdersHistoryWeekKeys(.develop),
                .receivedOrdersHistoryWeekKeys(.production),
                .receivedOrdersHistorySnapshot(.production)
            ]
        )
    }
}
