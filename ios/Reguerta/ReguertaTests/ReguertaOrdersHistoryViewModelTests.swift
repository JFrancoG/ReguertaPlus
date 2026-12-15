import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ReguertaOrdersHistoryViewModelTests {
    @Test(arguments: [-11, 14])
    func orderWeekDatesUseTheCalendarTimeZoneAcrossYears(utcOffsetHours: Int) throws {
        let timeZone = try #require(TimeZone(secondsFromGMT: utcOffsetHours * 3_600))
        let option = try #require(orderHistoryWeekOption(weekKey: "2020-W53", timeZone: timeZone))

        #expect(option.rangeLabel == "28 dic - 3 ene")
    }

    @Test(arguments: [
        ("Ecocesta 1 ud(s).", "1 ud.", "Ecocesta 1 ud."),
        ("1 ud(s).", "1 ud.", "1 ud."),
        ("Ecocesta 1 ud.", "1 ud.", "Ecocesta 1 ud."),
        ("Caja 11 ud(s).", "1 ud.", "Caja 11 ud(s)."),
        ("Caja 1,1 ud(s).", "1 ud.", "Caja 1,1 ud(s)."),
        ("Granel 1 kg", "1 ud.", "Granel 1 kg"),
        ("Eco basket 1 ud(s).", "1 unit", "Eco basket 1 unit")
    ])
    func personalOrderPackagingDisplaysSingularUnits(packaging: String, singleUnitLabel: String, expected: String) {
        let line = PersonalOrderSummaryLineContent(
            id: "fixture",
            productName: "Producto",
            packagingLine: packaging,
            quantityText: "2 uds.",
            subtotalText: "26,00 €"
        )

        #expect(line.displayedPackagingLine(singleUnitLabel: singleUnitLabel) == expected)
    }

    @Test func myOrdersHistoryPresentationUsesTheActiveEnglishLocale() throws {
        let option = try #require(
            orderHistoryWeekOption(
                weekKey: "2026-W27",
                locale: Locale(identifier: "en_US")
            )
        )
        let presentation = orderHistoryWeekPresentation(
            option,
            locale: Locale(identifier: "en_US"),
            weekLabel: "Week",
            shortWeekLabel: "Wk"
        )

        #expect(presentation.rangeLabel == "Jun 29 - Jul 5")
        #expect(presentation.title == "2026 Week 27")
        #expect(presentation.pickerLabel == "Jun 29 - Jul 5 · 2026 Wk 27")
    }

    @Test func orderSummariesLocalizeGenericUnitLabelsOnly() {
        #expect(
            localizedGenericOrderHistoryQuantityLabel(
                "1 ud.",
                singleLabel: "1 unit",
                pluralFormat: "%lld units"
            ) == "1 unit"
        )
        #expect(
            localizedGenericOrderHistoryQuantityLabel(
                "3 uds.",
                singleLabel: "1 unit",
                pluralFormat: "%lld units"
            ) == "3 units"
        )
        #expect(
            localizedGenericOrderHistoryQuantityLabel(
                "2 ud(s).",
                singleLabel: "1 unit",
                pluralFormat: "%lld units"
            ) == "2 units"
        )
        #expect(
            localizedGenericOrderHistoryQuantityLabel(
                "1 kg",
                singleLabel: "1 unit",
                pluralFormat: "%lld units"
            ) == "1 kg"
        )
    }

    @Test func myOrdersHistorySelectsPreviousIsoWeekAndExposesDateRange() async {
        let repository = InMemoryOrdersRepository()
        await repository.setOrderHistoryWeekKeys(["2026-W21"], forMemberId: "member_1")
        await repository.setPreviousOrder(previousOrderSnapshot(weekKey: "2026-W21"), forWeekKey: "2026-W21")
        let viewModel = makeMyOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: myOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 5, day: 25))
        )

        #expect(viewModel.selectedWeekKey == "2026-W21")
        #expect(viewModel.selectedWeek?.rangeLabel == "18 may - 24 may")
        #expect(viewModel.selectedWeek?.title == "2026 Semana 21")
        guard case .loaded(let snapshot) = viewModel.loadState else {
            Issue.record("Expected previous ISO week order to load")
            return
        }
        #expect(snapshot.weekKey == "2026-W21")
    }

    @Test func myOrdersHistoryBuildsContinuousPickerWeeksAndShowsIntermediateEmptyWeek() async {
        let repository = InMemoryOrdersRepository()
        await repository.setOrderHistoryWeekKeys(["2026-W19", "2026-W21"], forMemberId: "member_1")
        await repository.setPreviousOrder(previousOrderSnapshot(weekKey: "2026-W19"), forWeekKey: "2026-W19")
        await repository.setPreviousOrder(previousOrderSnapshot(weekKey: "2026-W21"), forWeekKey: "2026-W21")
        let viewModel = makeMyOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: myOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 5, day: 18))
        )

        #expect(viewModel.availableWeeks.map(\.weekKey) == ["2026-W19", "2026-W20", "2026-W21"])
        #expect(viewModel.selectedWeekKey == "2026-W20")
        #expect(viewModel.selectedWeek?.pickerLabel == "11 may - 17 may · 2026 Sem 20")
        #expect(viewModel.canGoPrevious)
        #expect(viewModel.canGoNext)
        #expect(viewModel.loadState == .empty)

        await viewModel.selectPreviousWeek()
        #expect(viewModel.selectedWeekKey == "2026-W19")
        #expect(!viewModel.canGoPrevious)
        guard case .loaded(let snapshot) = viewModel.loadState else {
            Issue.record("Expected first bounded order to load")
            return
        }
        #expect(snapshot.weekKey == "2026-W19")
    }

    @Test func myOrdersHistoryRetriesAnUnavailableWeekIndex() async {
        let repository = InMemoryOrdersRepository()
        await repository.setPreviousOrder(previousOrderSnapshot(weekKey: "2026-W19"), forWeekKey: "2026-W19")
        await repository.setPreviousOrderError(InMemoryOrdersRepositoryError.forcedFailure)
        let viewModel = makeMyOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(context: myOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 5, day: 25)))

        #expect(viewModel.loadState == .error)
        #expect(viewModel.availableWeeks.map(\.weekKey) == ["2026-W21"])
        #expect(!viewModel.canGoPrevious)

        await repository.setPreviousOrderError(nil)
        await viewModel.retry()

        #expect(viewModel.availableWeeks.map(\.weekKey) == ["2026-W19", "2026-W20", "2026-W21"])
        #expect(viewModel.selectedWeekKey == "2026-W21")
        #expect(viewModel.loadState == .empty)
        #expect(viewModel.canGoPrevious)
    }

    @Test func myOrdersHistoryRetryKeepsSelectedWeek() async {
        let repository = InMemoryOrdersRepository()
        await repository.setOrderHistoryWeekKeys(["2026-W21"], forMemberId: "member_1")
        let viewModel = makeMyOrdersHistoryViewModel(repository: repository)

        await viewModel.appear(
            context: myOrdersHistoryContext(nowMillis: testMillis(year: 2026, month: 5, day: 25))
        )
        await repository.setPreviousOrderError(InMemoryOrdersRepositoryError.forcedFailure)
        await viewModel.retry()

        #expect(viewModel.selectedWeekKey == "2026-W21")
        #expect(viewModel.loadState == .error)
    }

    @Test func myOrdersHistoryKeepsOneEnvironmentWhenAnObsoleteWeekLoadCompletesLate() async throws {
        let repository = EnvironmentSwitchOrdersRepository(
            blockedCalls: [.orderHistoryWeekKeys(.develop)],
            previousSnapshots: [
                .develop: previousOrderSnapshot(weekKey: "2026-W20"),
                .production: previousOrderSnapshot(weekKey: "2026-W21")
            ]
        )
        let currentMember = member(id: "member_1", ecoCommitmentMode: .weekly)
        let sessionViewModel = makeOrdersSessionViewModel(currentMember: currentMember)
        let viewModel = MyOrdersHistoryRouteViewModel(
            sessionViewModel: sessionViewModel,
            ordersRepository: repository
        )
        let obsoleteOperation = Task {
            await viewModel.appear(
                context: myOrdersHistoryContext(
                    nowMillis: testMillis(year: 2026, month: 5, day: 18),
                    currentMember: currentMember,
                    environment: .develop
                )
            )
        }
        defer { obsoleteOperation.cancel() }

        try await repository.waitForCallCount(1)
        authorizeOrdersSession(sessionViewModel, currentMember: currentMember, environment: .production)
        await viewModel.appear(
            context: myOrdersHistoryContext(
                nowMillis: testMillis(year: 2026, month: 5, day: 25),
                currentMember: currentMember,
                environment: .production
            )
        )
        await repository.resume(.orderHistoryWeekKeys(.develop))
        await obsoleteOperation.value

        guard case .loaded(let snapshot) = viewModel.loadState else {
            Issue.record("Expected the production order history snapshot to remain loaded")
            return
        }
        #expect(snapshot.weekKey == "2026-W21")
        #expect(
            await repository.recordedCalls() == [
                .orderHistoryWeekKeys(.develop),
                .orderHistoryWeekKeys(.production),
                .orderSummarySnapshot(.production)
            ]
        )
    }
}
