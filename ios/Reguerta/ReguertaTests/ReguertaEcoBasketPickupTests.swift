import Foundation
import Testing

@testable import Reguerta

struct ReguertaEcoBasketPickupTests {
    @Test func preparationCountsOnlyPickupWithoutChangingPaidOrdersOrHistory() throws {
        let luis = try pickupLine(for: "luis", fields: ["ecoBasketOptionAtOrder": "pickup"])
        let marta = try pickupLine(for: "marta", fields: ["ecoBasketOptionAtOrder": "no_pickup"])
        let lines = [luis, marta]
        let statuses: [String: ProducerOrderStatus] = ["luis": .prepared, "marta": .read]
        let preparation = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: statuses, purpose: .preparation)
        let history = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: statuses, purpose: .history)

        #expect(preparation.byProductRows.map(\.totalQuantity) == [1])
        #expect(history.byProductRows.map(\.totalQuantity) == [2])
        #expect(preparation.generalTotal == 26)
        #expect(history.generalTotal == 26)

        let luisOrder = try #require(preparation.byMemberGroups.first { $0.orderId == "luis" })
        let martaOrder = try #require(preparation.byMemberGroups.first { $0.orderId == "marta" })
        #expect(luisOrder.total == 13 && luisOrder.producerStatus == .prepared)
        #expect(martaOrder.total == 13 && martaOrder.producerStatus == .read)
        #expect(luisOrder.lines.map(\.skipsEcoBasketPickup) == [false])
        #expect(martaOrder.lines.map(\.skipsEcoBasketPickup) == [true])
        #expect(history.byMemberGroups.flatMap(\.lines).map(\.skipsEcoBasketPickup) == [false, true])
    }

    @Test func preparationKeepsPaidMemberOrderWhenOnlyLegacyNoPickupExists() throws {
        let marta = try pickupLine(for: "marta", fields: ["ecoBasketOption": "no_pickup"])
        let preparation = buildReceivedOrdersSnapshot(from: [marta], statusesByOrderId: [:], purpose: .preparation)

        #expect(preparation.byProductRows.isEmpty)
        #expect(preparation.generalTotal == 13)
        #expect(preparation.byMemberGroups.flatMap(\.lines).map(\.skipsEcoBasketPickup) == [true])
    }

    @Test func preparationTreatsMissingPickupAsNormalAndPrefersCurrentFieldEvenWhenNull() throws {
        let lines = [
            try pickupLine(for: "missing", fields: [:]),
            try pickupLine(for: "null", fields: ["ecoBasketOption": "no_pickup", "ecoBasketOptionAtOrder": NSNull()]),
            try pickupLine(for: "pickup", fields: ["ecoBasketOption": "no_pickup", "ecoBasketOptionAtOrder": "pickup"])
        ]
        let preparation = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: [:], purpose: .preparation)

        #expect(preparation.byProductRows.map(\.totalQuantity) == [3])
        #expect(preparation.generalTotal == 39)
        #expect(preparation.byMemberGroups.flatMap(\.lines).map(\.skipsEcoBasketPickup) == [false, false, false])
    }

    private func pickupLine(for order: String, fields: [String: Any]) throws -> ReceivedOrderLineRecord {
        let base: [String: Any] = [
            "orderId": order,
            "userId": order,
            "productId": "eco_basket",
            "productName": "Ecocesta de Huerta Norte",
            "packContainerName": "Ecocesta",
            "packContainerPlural": "Ecocestas",
            "quantity": 1,
            "subtotal": 13
        ]
        let document = base.merging(fields) { _, value in value }
        return try #require(receivedOrderLineRecord(from: document, fallbackDocumentID: order))
    }

    @Test func savedChoicePrefersCurrentFieldEvenWhenNull() {
        let current: [String: Any] = ["ecoBasketOptionAtOrder": ecoBasketOptionNoPickup]
        let legacy: [String: Any] = ["ecoBasketOption": ecoBasketOptionNoPickup]
        let normalPickup: [String: Any] = [
            "ecoBasketOption": ecoBasketOptionNoPickup, "ecoBasketOptionAtOrder": ecoBasketOptionPickup
        ]
        let explicitNull: [String: Any] = [
            "ecoBasketOption": ecoBasketOptionNoPickup, "ecoBasketOptionAtOrder": NSNull()
        ]

        #expect(myOrderPreviousLine(from: current).skipsEcoBasketPickup)
        #expect(myOrderPreviousLine(from: legacy).skipsEcoBasketPickup)
        #expect(!myOrderPreviousLine(from: normalPickup).skipsEcoBasketPickup)
        #expect(!myOrderPreviousLine(from: explicitNull).skipsEcoBasketPickup)
        #expect(!myOrderPreviousLine(from: [:]).skipsEcoBasketPickup)
    }

    @MainActor @Test func checkoutOnlyStoresThePickupChoiceForAnEcoBasket() throws {
        let basket = ecoBasketProduct(id: "basket", vendorId: "producer_even", price: 13)
        let vegetable = regularProduct(id: "vegetable", vendorId: "producer_even", name: "Zanahoria")
        let lines = buildMyOrderCheckoutLineSnapshots(
            products: [basket, vegetable],
            selectedQuantities: [basket.id: 1, vegetable.id: 1],
            selectedEcoBasketOptions: [basket.id: ecoBasketOptionNoPickup, vegetable.id: ecoBasketOptionNoPickup]
        )

        let basketLine = try #require(lines.first { $0.product.id == basket.id })
        let vegetableLine = try #require(lines.first { $0.product.id == vegetable.id })
        #expect(basketLine.ecoBasketOption == ecoBasketOptionNoPickup)
        #expect(basketLine.subtotal == 13)
        #expect(vegetableLine.ecoBasketOption == nil)
        #expect(vegetableLine.subtotal == 2)
    }

    @MainActor @Test func confirmedChoiceStaysVisibleWhileEditingUntilSavedAgain() async throws {
        let basket = ecoBasketProduct(id: "basket", vendorId: "producer_even", price: 13)
        let repository = InMemoryOrdersRepository()
        let nowMillis = testMillis(year: 2026, month: 5, day: 15)
        let viewModel = makeMyOrderViewModel(repository: repository, nowMillis: nowMillis)
        await viewModel.appear(context: myOrderContext(products: [basket], nowMillis: nowMillis))
        viewModel.increase(basket)
        viewModel.selectEcoBasketOption(productId: basket.id, option: ecoBasketOptionNoPickup)
        await viewModel.validateCheckout()

        #expect(viewModel.confirmedOrderGroups.first?.lines.first?.skipsEcoBasketPickup == true)
        #expect(viewModel.confirmedOrderGroups.first?.subtotal == 13)
        viewModel.acknowledgeCheckoutSuccess()
        viewModel.editConfirmedOrder()
        #expect(viewModel.selectedEcoBasketOption(for: basket) == ecoBasketOptionNoPickup)
        viewModel.selectEcoBasketOption(productId: basket.id, option: ecoBasketOptionPickup)
        #expect(viewModel.confirmedOrderGroups.first?.lines.first?.skipsEcoBasketPickup == true)
        await viewModel.validateCheckout()
        #expect(viewModel.confirmedOrderGroups.first?.lines.first?.skipsEcoBasketPickup == false)
        #expect(await repository.submissions().map(\.selectedEcoBasketOptions) == [
            [basket.id: ecoBasketOptionNoPickup], [basket.id: ecoBasketOptionPickup]
        ])
    }
}
