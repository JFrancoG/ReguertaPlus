import Testing

@testable import Reguerta

@MainActor
struct DeliveryCalendarDefaultWeekTests {
    @Test(arguments: [true, false])
    func openPrefersTheNextOfferedWeekAndKeepsTheCurrentWeekEditable(_ offersLaterWeeks: Bool) async {
        let current = testDeliveryShift(id: "current", year: 2027, month: 9, day: 8)
        let next = testDeliveryShift(id: "next", year: 2027, month: 9, day: 15)
        let later = testDeliveryShift(id: "later", year: 2027, month: 9, day: 22)
        let shifts = offersLaterWeeks ? [later, current, next] : [current]
        let viewModel = makeCalendarViewModel(shifts: shifts, now: 1_820_230_200_000)
        await viewModel.refreshShifts()

        viewModel.openCalendarWeekPicker()

        #expect(viewModel.isDeliveryCalendarWeekPickerPresented)
        #expect(viewModel.selectedDeliveryCalendarWeekKey == (offersLaterWeeks ? "2027-W37" : "2027-W36"))
        #expect(viewModel.futureDeliveryWeeks.map(\.weekKey) ==
                (offersLaterWeeks ? ["2027-W36", "2027-W37", "2027-W38"] : ["2027-W36"]))
        #expect(!viewModel.hasDeliveryCalendarDayChange)

        viewModel.selectCalendarWeekForEditing("2027-W36")
        viewModel.selectedDeliveryCalendarWeekday = .thursday

        #expect(viewModel.selectedDeliveryCalendarWeekKey == "2027-W36")
        #expect(viewModel.hasDeliveryCalendarDayChange)
    }

    @Test func openUsesTheMadridWeekWhenUtcIsStillInThePreviousIsoYear() async {
        let current = testDeliveryShift(id: "current", year: 2021, month: 1, day: 6)
        let next = testDeliveryShift(id: "next", year: 2021, month: 1, day: 13)
        // 2021-01-03 23:30 UTC is Monday, January 4 in Madrid.
        let viewModel = makeCalendarViewModel(shifts: [current, next], now: 1_609_716_600_000)
        await viewModel.refreshShifts()

        viewModel.openCalendarWeekPicker()

        #expect(viewModel.selectedDeliveryCalendarWeekKey == "2021-W02")
    }

    private func makeCalendarViewModel(shifts: [ShiftAssignment], now: Int64) -> ShiftsFeatureViewModel {
        let admin = adminMember(id: "calendar_admin", displayName: "Admin")
        return makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            shiftRepository: InMemoryShiftRepository(items: shifts),
            nowMillisProvider: { now }
        )
    }
}
