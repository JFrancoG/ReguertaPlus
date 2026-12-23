import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct DevelopCartReservationTests {
    @Test func producerDayBlocksBothCheckoutPaths() async {
        let thursday = testMillis(year: 2026, month: 5, day: 14)
        let product = regularProduct(id: "apple", vendorId: "producer_even", name: "Manzana")
        let repository = InMemoryOrdersRepository()
        let model = makeMyOrderViewModel(repository: repository, nowMillis: thursday)
        model.developCheckout = { _ in Issue.record("Producer day must not reserve stock") }
        await model.appear(context: myOrderContext(products: [product], nowMillis: thursday))
        model.increase(product)
        #expect(model.selectedUnits == 0)
        #expect(model.isReadOnlyMode)
        await model.validateCheckout()
        #expect(await repository.submissions().isEmpty)
    }

    @Test func pendingW01ReservationNeverWritesAnOrdinaryOrderOrConfirmsEarly() async {
        let saturday = testMillis(year: 2027, month: 1, day: 9)
        let product = regularProduct(id: "apple", vendorId: "producer_even", name: "Manzana")
        let repository = InMemoryOrdersRepository()
        let model = makeMyOrderViewModel(repository: repository, nowMillis: saturday)
        var requests: [MyOrderCheckoutRequest] = []
        model.developCheckout = { requests.append($0) }
        await model.appear(context: myOrderContext(products: [product], nowMillis: saturday))
        model.increase(product)
        await model.validateCheckout()
        #expect(requests.count == 1)
        #expect(requests.first?.weekKey == "2027-W01")
        #expect(requests.first?.selectedQuantities == [product.id: 1])
        #expect(model.checkoutAlert == nil)
        #expect(model.confirmedQuantities.isEmpty)
        #expect(await repository.submissions().isEmpty)
    }
}
