import Testing

@testable import Reguerta

@MainActor
struct SettingsCalendarLoadFailureTests {
    @Test func currentSettingsFailureCanBeDismissedWithoutRefreshingOrBlockingTheEditor() async throws {
        let admin = adminMember(id: "admin_calendar", displayName: "Admin")
        let repository = RejectingSettingsCalendarReadRepository()
        let viewModel = makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            deliveryCalendarRepository: repository,
            nowMillisProvider: { 1_820_230_200_000 }
        )
        viewModel.shiftsFeed = [shift(
            id: "delivery_w37",
            type: .delivery,
            dateMillis: 1_821_002_400_000,
            assignedUserIds: [admin.id]
        )]

        let refresh = try #require(viewModel.requestSettingsDeliveryCalendarRefresh())
        defer { repository.read.cancelAll() }
        try await repository.read.waitUntilStarted()
        repository.read.complete()
        await refresh.value

        let failure = try #require(viewModel.visibleSettingsCalendarLoadFailure)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(!viewModel.isLoadingDeliveryCalendar)
        viewModel.dismissSettingsCalendarLoadFailure(id: failure.id)
        #expect(viewModel.visibleSettingsCalendarLoadFailure == nil)

        viewModel.openCalendarWeekPicker()
        #expect(viewModel.isDeliveryCalendarWeekPickerPresented)
        #expect(viewModel.selectedDeliveryCalendarWeekKey == "2027-W37")
        #expect(viewModel.selectedDeliveryCalendarWeekday == .wednesday)
        #expect(await repository.readCount == 1)
        #expect(await repository.writeCount == 0)
    }

    @Test(arguments: [false, true])
    func settingsFailureFromAnExpiredVisitDoesNotPresentADialog(signsOut: Bool) async throws {
        let admin = adminMember(id: "admin_calendar", displayName: "Admin")
        let repository = RejectingSettingsCalendarReadRepository()
        let viewModel = makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            deliveryCalendarRepository: repository
        )
        let refresh = try #require(viewModel.requestSettingsDeliveryCalendarRefresh())
        defer { repository.read.cancelAll() }
        try await repository.read.waitUntilStarted()
        if signsOut {
            viewModel.sessionViewModel.mode = .signedOut
        } else {
            viewModel.leaveDeliveryCalendarSettingsVisit()
        }
        repository.read.complete()
        await refresh.value

        #expect(viewModel.visibleSettingsCalendarLoadFailure == nil)
        let expectedBanner = signsOut ? nil : AccessL10nKey.feedbackUnableLoadData
        #expect(viewModel.feedbackCenter.messageKey == expectedBanner)
        #expect(!viewModel.isLoadingDeliveryCalendar)
        #expect(await repository.readCount == 1)
    }
}

private actor RejectingSettingsCalendarReadRepository: DeliveryCalendarRepository {
    let read = SessionRevisionOperation()
    private(set) var readCount = 0
    private(set) var writeCount = 0

    func defaultDeliveryDayOfWeek(environment _: SessionEnvironment) async -> DeliveryWeekday { .wednesday }

    func allOverrides(environment _: SessionEnvironment) async throws -> [DeliveryCalendarOverride] {
        readCount += 1
        try await read.suspend()
        throw RepositoryError.unavailable(resource: "deliveryCalendar")
    }

    func upsertOverride(
        _ override: DeliveryCalendarOverride,
        environment _: SessionEnvironment
    ) async -> DeliveryCalendarOverride {
        writeCount += 1
        return override
    }

    func deleteOverride(weekKey _: String, environment _: SessionEnvironment) async {
        writeCount += 1
    }
}
