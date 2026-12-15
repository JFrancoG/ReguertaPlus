import Testing

@testable import Reguerta

@MainActor
struct ReguertaHomeNavigationTests {
    @Test func notificationEditorBackReturnsToDashboard() {
        let rootViewModel = ReguertaAppEnvironment.preview().accessRootViewModel
        rootViewModel.homeDestination = .adminBroadcast

        rootViewModel.handleHomePrimaryAction()

        #expect(rootViewModel.homeDestination == .dashboard)
    }

    @Test(arguments: [false, true])
    func backFromUnchangedOrderEditingShowsSavedSummary(opensCart: Bool) async throws {
        let (root, product) = try await openConfirmedOrderForEditing()
        let order = root.myOrderViewModel
        let back = try #require(root.homeShellHeaderConfiguration.leadingAction)

        if opensCart {
            order.increase(product)
            order.decrease(product)
            order.selectEcoBasketOption(productId: product.id, option: ecoBasketOptionNoPickup)
            order.selectEcoBasketOption(productId: product.id, option: ecoBasketOptionPickup)
            order.toggleCart()
            try #require(root.isMyOrderCartOverlayVisible)
        }

        back.action()

        #expect(root.homeDestination == .myOrder)
        let displayedAction = root.homeShellHeaderConfiguration.trailingAction
        #expect(displayedAction?.accessibilityIdentifier == "home.topBar.editOrderButton")
        #expect(!root.isMyOrderCartOverlayVisible)
        #expect(order.confirmedOrderGroups.first?.subtotal == 13)

        back.action()

        #expect(root.homeDestination == .dashboard)
    }

    @Test(arguments: [false, true])
    func backFromChangedOrderEditingKeepsLocalDraft(changesPickup: Bool) async throws {
        let (root, product) = try await openConfirmedOrderForEditing()
        let order = root.myOrderViewModel
        let back = try #require(root.homeShellHeaderConfiguration.leadingAction)
        if changesPickup {
            order.selectEcoBasketOption(productId: product.id, option: ecoBasketOptionNoPickup)
        } else {
            order.increase(product)
        }

        back.action()
        await order.cartPersistenceTask?.value

        #expect(root.homeDestination == .dashboard)
        let savedOrder = await order.cartStore.readConfirmed(storageKey: order.cartStorageKey)
        let draft = await order.cartStore.readCart(storageKey: order.cartStorageKey)
        let repository = try #require(order.ordersRepository as? InMemoryOrdersRepository)
        let expectedQuantity = changesPickup ? 1 : 2
        let expectedPickup = changesPickup ? ecoBasketOptionNoPickup : ecoBasketOptionPickup
        #expect(await repository.submissions().count == 1)
        #expect(savedOrder.selectedQuantities == [product.id: 1])
        #expect(savedOrder.selectedEcoBasketOptions == [product.id: ecoBasketOptionPickup])
        #expect(draft.selectedQuantities == [product.id: expectedQuantity])
        #expect(draft.selectedEcoBasketOptions == [product.id: expectedPickup])
    }

    private func openConfirmedOrderForEditing() async throws -> (AccessRootViewModel, Product) {
        let nowMillis = testMillis(year: 2026, month: 5, day: 15)
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: nowMillis)
        let root = ReguertaAppEnvironment.preview(developmentTimeMachine: clock).accessRootViewModel
        let currentMember = member(id: "member_1", ecoCommitmentMode: .weekly)
        let product = ecoBasketProduct(id: "ecocesta", vendorId: "producer_even", price: 13)
        authorizeOrdersSession(root.sessionViewModel, currentMember: currentMember)
        root.dispatchShell(.sessionAuthenticated)
        root.homeDestination = .myOrder
        let order = root.myOrderViewModel
        let context = myOrderContext(products: [product], nowMillis: nowMillis, currentMember: currentMember)
        await order.appear(context: context)
        order.increase(product)
        await order.validateCheckout()
        order.acknowledgeCheckoutSuccess()
        let edit = try #require(root.homeShellHeaderConfiguration.trailingAction)
        try #require(edit.accessibilityIdentifier == "home.topBar.editOrderButton")
        edit.action()
        return (root, product)
    }
}
