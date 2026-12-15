import Foundation
import Testing

@testable import Reguerta

@MainActor
struct ReguertaEcocestaPricingTests {
    @Test func catalogAndOrderingUseTheEffectiveEcocestaPriceWithoutChangingTheListing() async {
        let vendor = producer(id: "producer_even", parity: .even)
        let basket = ecoBasketProduct(id: "eco", vendorId: vendor.id, price: 10)
        let productRepository = InMemoryProductRepository(items: [basket])
        let viewModel = await makeProductsViewModel(
            currentMember: vendor,
            members: [vendor],
            productRepository: productRepository,
            ecocestaPricingRepository: FixedEcocestaPricingRepository(
                rateSchedule: EcocestaPriceSchedule(
                    baselinePriceCents: 1200,
                    changes: ["2026-W20": 1300, "2026-W21": 1400]
                )
            ),
            nowMillis: testMillis(year: 2026, month: 5, day: 15)
        )

        await viewModel.refreshCatalog()
        await viewModel.refreshOrderingProducts()

        #expect(viewModel.displayPrice(for: basket) == 13.0.euroCurrencyText())
        #expect(viewModel.myOrderProducts.first?.price == 13)
        #expect(await productRepository.allProducts(environment: .develop).first?.price == 10)
    }

    @Test func orderingKeepsTheBasketRequirementWhenTheCurrentPriceIsMissing() async throws {
        let vendor = producer(id: "producer_even", parity: .even)
        let basket = ecoBasketProduct(id: "eco", vendorId: vendor.id, price: 13)
        let ordinaryProduct = regularProduct(id: "tomatoes", vendorId: vendor.id, name: "Tomates")
        let viewModel = await makeProductsViewModel(
            currentMember: vendor,
            members: [vendor],
            ecocestaPricingRepository: FixedEcocestaPricingRepository(
                rateSchedule: EcocestaPriceSchedule(baselinePriceCents: nil, changes: ["2026-W21": 1400])
            )
        )

        let ordinaryProducts = try await viewModel.applyEcocestaOrderingPrices(
            [ordinaryProduct],
            weekKey: "2026-W20",
            environment: .develop
        )
        #expect(ordinaryProducts == [ordinaryProduct])
        await #expect(throws: RepositoryError.invalidData(resource: "ecocestaPricing.effectivePrice")) {
            try await viewModel.applyEcocestaOrderingPrices(
                [basket, ordinaryProduct],
                weekKey: "2026-W20",
                environment: .develop
            )
        }
    }

    @Test func myOrderViewModelWaitsUntilTwoDaysAfterDeliveryToSubmit() async {
        let nowMillis = testMillis(year: 2026, month: 5, day: 14)
        let product = regularProduct(id: "tomato", vendorId: "producer_even", name: "Tomates")
        let repository = InMemoryOrdersRepository()
        let viewModel = makeMyOrderViewModel(repository: repository, nowMillis: nowMillis)

        await viewModel.appear(context: myOrderContext(products: [product], nowMillis: nowMillis))
        viewModel.increase(product)
        #expect(!viewModel.canSubmitCheckout)
        await viewModel.validateCheckout()

        #expect(viewModel.checkoutAlert?.id == "orderWindowClosed")
        #expect(await repository.submissions().isEmpty)
    }

    @Test(arguments: [false, true])
    func editingAnExistingEcocestaPreservesItsSavedPrice(omitsDefaultPickup: Bool) async {
        let nowMillis = testMillis(year: 2026, month: 5, day: 15)
        let basket = ecoBasketProduct(id: "eco", vendorId: "producer_even", price: 13)
        let anotherBasket = ecoBasketProduct(id: "eco-other", vendorId: "producer_even", price: 13)
        let repository = InMemoryOrdersRepository()
        let cartStore = InMemoryMyOrderCartStore()
        let savedLine = MyOrderPreviousOrderLine(
            vendorId: basket.vendorId,
            companyName: basket.companyName,
            productName: basket.name,
            packagingLine: "Ecocesta",
            quantityLabel: "1",
            subtotal: 10,
            productID: basket.id,
            priceAtOrder: 10
        )
        let group = MyOrderPreviousOrderGroup(
            vendorId: basket.vendorId,
            companyName: basket.companyName,
            lines: [savedLine],
            subtotal: 10
        )
        let previousOrder = MyOrderPreviousOrderSnapshot(weekKey: "2026-W20", groups: [group], total: 10)
        await repository.setPreviousOrder(previousOrder, forWeekKey: "2026-W20")
        let storageKey = myOrderLocalStateStorageKey(memberId: "member_1", weekKey: "2026-W20", environment: .develop)
        let quantities = [basket.id: 1]
        let pickup = [basket.id: ecoBasketOptionPickup]
        let confirmedPickup = omitsDefaultPickup ? [:] : pickup
        let confirmed = MyOrderCartSnapshot(selectedQuantities: quantities, selectedEcoBasketOptions: confirmedPickup)
        let draft = MyOrderCartSnapshot(selectedQuantities: quantities, selectedEcoBasketOptions: pickup)
        await cartStore.persistConfirmed(storageKey: storageKey, snapshot: confirmed)
        await cartStore.persistCart(storageKey: storageKey, snapshot: draft)
        let viewModel = makeMyOrderViewModel(repository: repository, cartStore: cartStore, nowMillis: nowMillis)

        await viewModel.appear(context: myOrderContext(products: [basket, anotherBasket], nowMillis: nowMillis))
        #expect(viewModel.cartTotal == 10)
        #expect(viewModel.isReadOnlyConfirmedView)
        viewModel.editConfirmedOrder()
        #expect(!viewModel.canSubmitCheckout)
        viewModel.selectEcoBasketOption(productId: basket.id, option: ecoBasketOptionNoPickup)
        #expect(viewModel.confirmedOrderGroups.first?.lines.first?.skipsEcoBasketPickup == false)
        await viewModel.validateCheckout()

        guard case .readyToSubmit(let total, _) = viewModel.checkoutAlert else {
            Issue.record("Expected updated order confirmation")
            return
        }
        #expect(total == 10)
        #expect(viewModel.confirmedOrderGroups.first?.lines.first?.skipsEcoBasketPickup == true)
        #expect(await repository.submissions().count == 1)
    }

    @Test func paidLegacyAmountOverridesItsProjectedCataloguePrice() {
        let paid: [String: Any] = ["quantity": 2, "subtotal": 26, "priceAtOrder": 14]
        let migrated: [String: Any] = ["quantity": "2", "subtotal": "26,00", "priceAtOrder": "14,00"]
        let priceOnly: [String: Any] = ["quantity": 2, "priceAtOrder": 14]
        let corrupt: [String: Any] = ["quantity": 2, "subtotal": 0, "priceAtOrder": 14]
        #expect(myOrderSavedEcocestaPrice(from: paid) == 13)
        #expect(myOrderPreviousLine(from: paid).priceAtOrder == 13)
        #expect(myOrderPreviousLine(from: paid).subtotal == 26)
        #expect(myOrderPreviousLine(from: migrated).priceAtOrder == 13)
        #expect(myOrderPreviousLine(from: migrated).subtotal == 26)
        #expect(myOrderSavedEcocestaPrice(from: priceOnly) == 14)
        #expect(myOrderSavedEcocestaPrice(from: corrupt) == nil)
    }

    @Test func priceEntryUsesTheAgreedAmountEvenIfDraftHasAnotherPrice() async {
        let vendor = producer(id: "producer_even", parity: .even)
        let existing = ecoBasketProduct(id: "existing", vendorId: vendor.id, price: 10)
        let productRepository = InMemoryProductRepository(items: [existing])
        let viewModel = await makeProductsViewModel(
            currentMember: vendor,
            members: [vendor],
            productRepository: productRepository,
            ecocestaPricingRepository: FixedEcocestaPricingRepository(
                rateSchedule: EcocestaPriceSchedule(baselinePriceCents: 1300, changes: [:])
            )
        )
        await viewModel.refreshCatalog()
        viewModel.startEditing(productId: existing.id)
        await viewModel.refreshEditorEcocestaPrice()
        viewModel.updateDraft { $0.price = "99" }

        #expect(viewModel.editorEcocestaPrice == .available(1300))
        #expect(await viewModel.save())
        #expect(await productRepository.allProducts(environment: .develop).first?.price == 13)
    }

    @Test(arguments: [
        (nil as String?, nil as String?, false),
        ("no_pickup", nil, true),
        (nil, "no_pickup", true),
        ("pickup", "no_pickup", false),
        ("no_pickup", "pickup", true),
        ("unknown", nil, false)
    ])
    func savedOrderLineShowsOnlyExplicitNoPickup(current: String?, legacy: String?, skipsPickup: Bool) {
        var document: [String: Any] = ["productName": "Ecocesta", "quantity": 1, "subtotal": 13]
        if let current { document["ecoBasketOptionAtOrder"] = current }
        if let legacy { document["ecoBasketOption"] = legacy }

        #expect(myOrderPreviousLine(from: document).skipsEcoBasketPickup == skipsPickup)
    }

    @Test func currentNullPickupOptionTakesPrecedenceOverMigratedNoPickup() {
        let document: [String: Any] = [
            "productName": "Ecocesta",
            "quantity": 1,
            "subtotal": 13,
            "ecoBasketOptionAtOrder": NSNull(),
            "ecoBasketOption": "no_pickup"
        ]

        #expect(!myOrderPreviousLine(from: document).skipsEcoBasketPickup)
    }
}

struct FixedEcocestaPricingRepository: EcocestaPricingRepository {
    let rateSchedule: EcocestaPriceSchedule

    func schedule(environment: SessionEnvironment) async -> EcocestaPriceSchedule? {
        rateSchedule
    }
}
