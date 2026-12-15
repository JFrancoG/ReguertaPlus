import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ReguertaOrdersViewModelTests {
    @Test func newAndEditedOrdersUseTheSameCheckoutTitle() {
        let viewModel = makeMyOrderViewModel()
        let expectedTitle = Bundle.main.preferredLocalizations.first == "es" ? "Finalizar pedido" : "Finish order"

        #expect(viewModel.finalizeCheckoutTitle == expectedTitle)

        viewModel.confirmedQuantities = ["tomato": 1]

        #expect(viewModel.finalizeCheckoutTitle == expectedTitle)
    }

    @Test func myOrderDynamicCopyResolvesFromTheLocalizationCatalog() throws {
        let total = l10n(AccessL10nKey.myOrderConfirmedTotalFormat, "€4.63")
        let remaining = l10n(AccessL10nKey.myOrderStockRemainingFormat, "3")
        let editableNote = l10n(AccessL10nKey.myOrderEditableUntilSundayNote)

        #expect(total != AccessL10nKey.myOrderConfirmedTotalFormat)
        #expect(total.contains("€4.63"))
        #expect(remaining != AccessL10nKey.myOrderStockRemainingFormat)
        #expect(remaining.contains("3"))
        #expect(editableNote != AccessL10nKey.myOrderEditableUntilSundayNote)
        let spanishURL = try #require(Bundle.main.url(forResource: "es", withExtension: "lproj"))
        let spanish = try #require(Bundle(url: spanishURL))
        let deadline = NSLocalizedString(AccessL10nKey.myOrderEditableUntilSundayNote, bundle: spanish, comment: "")
        #expect(deadline == "Pedido modificable hasta el domingo a las 23:59")
    }

    @Test func myOrderPackagingLineKeepsContainerAndMeasureQuantitiesSeparate() {
        #expect(
            myOrderPackagingLine(from: [
                "packContainerName": "Caja",
                "packContainerQty": NSNumber(value: 1),
                "unitQty": NSNumber(value: 6),
                "unitName": "unidad",
                "unitPlural": "ud(s)."
            ]) == "Caja 6 ud(s)."
        )
        #expect(
            myOrderPackagingLine(from: [
                "packContainerName": "Caja",
                "packContainerQty": NSNumber(value: 2),
                "unitQty": NSNumber(value: 6),
                "unitName": "unidad",
                "unitPlural": "ud(s)."
            ]) == "2 Caja 6 ud(s)."
        )
        #expect(
            myOrderPackagingLine(from: [
                "packContainerName": "Paquete",
                "packContainerQty": NSNumber(value: 1),
                "unitQty": NSNumber(value: 500),
                "unitName": "gramo",
                "unitPlural": "gramos",
                "unitAbbreviation": "g"
            ]) == "Paquete 500 g"
        )
        #expect(
            myOrderPackagingLine(from: [
                "packContainerName": "Pieza",
                "packContainerQty": NSNumber(value: 1),
                "unitQty": NSNumber(value: 1),
                "unitName": "kilo",
                "unitPlural": "kilos",
                "unitAbbreviation": "kg"
            ]) == "Pieza 1 kg"
        )
    }

    @Test func myOrderPackagingLineUsesTheRequestedLocaleForDecimalQuantities() {
        #expect(
            myOrderPackagingLine(
                from: [
                    "packContainerName": "Pieza",
                    "packContainerQty": NSNumber(value: 1),
                    "unitQty": NSNumber(value: 0.5),
                    "unitName": "kilo",
                    "unitPlural": "kilos",
                    "unitAbbreviation": "kg"
                ],
                locale: Locale(identifier: "en_US")
            ) == "Pieza 0.5 kg"
        )
        #expect(
            myOrderPackagingLine(
                from: [
                    "packContainerName": "Pieza",
                    "packContainerQty": NSNumber(value: 1),
                    "unitQty": NSNumber(value: 0.125),
                    "unitName": "kilo",
                    "unitPlural": "kilos",
                    "unitAbbreviation": "kg"
                ],
                locale: Locale(identifier: "en_US")
            ) == "Pieza 0.125 kg"
        )
    }

    @Test func activeProductPackagingLineKeepsContainerAndMeasureQuantitiesSeparate() {
        let viewModel = makeMyOrderViewModel()
        let fraction = activeOrderPackagingProduct(packContainerQty: 0.5)
        let single = activeOrderPackagingProduct(packContainerQty: 1, unitQuantity: 1)
        let pluralContainers = activeOrderPackagingProduct(packContainerQty: 2)
        let noPlural = activeOrderPackagingProduct(packContainerQty: 2, containerPlural: " ")
        let noMeasure = activeOrderPackagingProduct(packContainerQty: 1, unitName: "", unitPlural: "")

        #expect(viewModel.packContainerLine(for: fraction) == "Caja 6 ud(s).")
        #expect(viewModel.packContainerLine(for: single) == "Caja 1 unidad")
        #expect(viewModel.packContainerLine(for: pluralContainers) == "2 Cajas 6 ud(s).")
        #expect(viewModel.packContainerLine(for: noPlural) == "2 Caja 6 ud(s).")
        #expect(viewModel.packContainerLine(for: noMeasure) == "Caja")
    }

    @Test func activeProductPackagingLineLocalizesBothQuantities() {
        let viewModel = makeMyOrderViewModel()
        let product = activeOrderPackagingProduct(packContainerQty: 1.5, unitQuantity: 0.75, unitAbbreviation: " kg ")
        let spanish = viewModel.packContainerLine(for: product, locale: Locale(identifier: "es_ES"))
        let english = viewModel.packContainerLine(for: product, locale: Locale(identifier: "en_US"))

        #expect(spanish == "1,5 Cajas 0,75 kg")
        #expect(english == "1.5 Cajas 0.75 kg")
    }

    @Test func activeCatalogShowsAnEquivalentPackagingDescriptionOnce() {
        let viewModel = makeMyOrderViewModel()
        let duplicate = activeOrderPackagingProduct(packContainerQty: 2, description: "  2  CAJAS\n6 ud(s). ")
        let detail = "2 Cajas 6 ud(s). · De corral"
        let descriptive = activeOrderPackagingProduct(packContainerQty: 2, description: " \(detail) ")
        let blank = activeOrderPackagingProduct(packContainerQty: 1, description: "  \t ")

        let copy = viewModel.catalogProductCopy(for: duplicate)
        #expect(copy.description == nil)
        #expect(copy.packagingLine == "2 Cajas 6 ud(s).")
        #expect(viewModel.catalogProductCopy(for: descriptive).description == detail)
        #expect(viewModel.catalogProductCopy(for: blank).description == nil)
    }

    @Test func receivedOrdersCopyResolvesFromTheLocalizationCatalog() {
        let keys = [
            AccessL10nKey.receivedOrdersTitle,
            AccessL10nKey.receivedOrdersTabsTitle,
            AccessL10nKey.receivedOrdersWindowClosedTitle,
            AccessL10nKey.receivedOrdersWindowClosedBody,
            AccessL10nKey.receivedOrdersEmptyTitle,
            AccessL10nKey.receivedOrdersStatusPermissionDenied,
            AccessL10nKey.receivedOrdersStatusFailure,
            AccessL10nKey.receivedOrdersStatusSaveError,
            AccessL10nKey.receivedOrdersMarkPrepared,
            AccessL10nKey.receivedOrdersMarkDelivered,
            AccessL10nKey.receivedOrdersReturnToReceived,
            AccessL10nKey.receivedOrdersStatusReceived,
            AccessL10nKey.receivedOrdersStatusMarkPreparedFailure,
            AccessL10nKey.receivedOrdersStatusMarkDeliveredFailure,
            AccessL10nKey.receivedOrdersStatusMarkReceivedFailure
        ]

        for key in keys {
            #expect(l10n(key) != key)
        }
    }
}

extension ReguertaOrdersViewModelTests {
    @Test func myOrderViewModelPersistsDraftImmediatelyInUserDefaultsCartStore() async {
        let suiteName = "ReguertaOrdersViewModelTests.\(UUID().uuidString)"
        guard let userDefaults = UserDefaults(suiteName: suiteName) else {
            Issue.record("Expected test UserDefaults suite")
            return
        }
        defer {
            userDefaults.removePersistentDomain(forName: suiteName)
        }
        let product = regularProduct(id: "tomato", vendorId: "producer_even", name: "Tomates")
        let storageKey = myOrderLocalStateStorageKey(memberId: "member_1", weekKey: "2026-W20", environment: .develop)
        let viewModel = makeMyOrderViewModel(cartStore: UserDefaultsMyOrderCartStore(userDefaults: userDefaults))

        await viewModel.appear(context: myOrderContext(products: [product]))
        viewModel.increase(product)
        let restoredDraft = readMyOrderCartSnapshot(userDefaults: userDefaults, storageKey: storageKey)

        #expect(restoredDraft.selectedQuantities == [product.id: 1])
    }

    @Test func myOrderViewModelSanitizesQuantitiesAgainstStockAndCommitments() async {
        let product = finiteStockProduct(
            regularProduct(id: "avocado", vendorId: "producer_even", name: "Aguacates"),
            stock: 5
        )
        let viewModel = makeMyOrderViewModel()

        await viewModel.appear(
            context: myOrderContext(
                products: [product],
                seasonalCommitments: [
                    seasonalCommitment(productId: product.id, fixedQtyPerOfferedWeek: 3)
                ]
            )
        )
        viewModel.selectedQuantities = [product.id: 8]
        viewModel.sanitizeSelectedStateForCurrentProducts()

        #expect(viewModel.selectedQuantities == [product.id: 3])
    }

    @Test func myOrderViewModelBlocksCheckoutWithExistingValidation() async {
        let product = regularProduct(id: "avocado", vendorId: "producer_even", name: "Aguacates")
        let viewModel = makeMyOrderViewModel()
        await viewModel.appear(
            context: myOrderContext(
                products: [product],
                seasonalCommitments: [
                    seasonalCommitment(productId: product.id, fixedQtyPerOfferedWeek: 1)
                ]
            )
        )

        await viewModel.validateCheckout()

        guard case .missingCommitments(let names) = viewModel.checkoutAlert else {
            Issue.record("Expected missing commitment checkout alert")
            return
        }
        #expect(names == ["Aguacates"])
    }

    @Test func myOrderViewModelPersistsSuccessfulCheckoutAndConfirmedSnapshot() async {
        let repository = InMemoryOrdersRepository()
        let cartStore = InMemoryMyOrderCartStore()
        let product = regularProduct(id: "tomato", vendorId: "producer_even", name: "Tomates")
        let nowMillis = testMillis(year: 2026, month: 5, day: 15)
        let viewModel = makeMyOrderViewModel(repository: repository, cartStore: cartStore, nowMillis: nowMillis)

        await viewModel.appear(context: myOrderContext(products: [product], nowMillis: nowMillis))
        viewModel.increase(product)
        await viewModel.validateCheckout()

        guard case .readyToSubmit(let total, let noPickupEcoBaskets) = viewModel.checkoutAlert else {
            Issue.record("Expected checkout success alert")
            return
        }
        let confirmedStorageKey = myOrderLocalStateStorageKey(
            memberId: "member_1",
            weekKey: "2026-W20",
            environment: .develop
        )
        let confirmed = await cartStore.readConfirmed(storageKey: confirmedStorageKey)
        let submissions = await repository.submissions()
        #expect(total == 2.0)
        #expect(noPickupEcoBaskets == 0)
        #expect(confirmed.selectedQuantities == [product.id: 1])
        #expect(submissions.count == 1)
        #expect(submissions.first?.weekKey == "2026-W20")
    }

    @Test func myOrderViewModelLoadsEmptyAndErrorPreviousOrderStates() async {
        let repository = InMemoryOrdersRepository()
        let viewModel = makeMyOrderViewModel(repository: repository)

        await viewModel.appear(context: myOrderContext(nowMillis: testMillis(year: 2026, month: 5, day: 11)))
        #expect(viewModel.previousOrderState == .empty)

        await repository.setPreviousOrderError(InMemoryOrdersRepositoryError.forcedFailure)
        await viewModel.retryPreviousOrder()
        #expect(viewModel.previousOrderState == .error)
    }

    @Test func myOrderViewModelShowsDatabaseOrderForCurrentWeekWhenLocalConfirmationIsMissing() async {
        let repository = InMemoryOrdersRepository()
        await repository.setPreviousOrder(previousOrderSnapshot(weekKey: "2026-W20"), forWeekKey: "2026-W20")
        let viewModel = makeMyOrderViewModel(
            repository: repository,
            nowMillis: testMillis(year: 2026, month: 5, day: 15)
        )

        await viewModel.appear(context: myOrderContext(nowMillis: testMillis(year: 2026, month: 5, day: 15)))

        #expect(viewModel.shouldShowDatabaseOrderSummary)
        #expect(viewModel.isReadOnlyMode)
        guard case .loaded(let snapshot) = viewModel.previousOrderState else {
            Issue.record("Expected current-week database order to load")
            return
        }
        #expect(snapshot.weekKey == "2026-W20")
    }

    @Test func myOrderViewModelShowsPreviousWeekOrderDuringDeliveryWindow() async {
        let repository = InMemoryOrdersRepository()
        await repository.setPreviousOrder(previousOrderSnapshot(weekKey: "2026-W19"), forWeekKey: "2026-W19")
        let viewModel = makeMyOrderViewModel(
            repository: repository,
            nowMillis: testMillis(year: 2026, month: 5, day: 13)
        )

        await viewModel.appear(context: myOrderContext(nowMillis: testMillis(year: 2026, month: 5, day: 13)))

        #expect(viewModel.isConsultaPhase)
        #expect(viewModel.shouldShowDatabaseOrderSummary)
        guard case .loaded(let snapshot) = viewModel.previousOrderState else {
            Issue.record("Expected previous-week database order to load")
            return
        }
        #expect(snapshot.weekKey == "2026-W19")
    }

    @Test func myOrderConsultaWindowUsesWednesdayWhenNoDeliveryCalendarOverrideEvenIfShiftIsLater() {
        let window = resolveMyOrderConsultaWindow(
            defaultDeliveryDayOfWeek: .wednesday,
            deliveryCalendarOverrides: [],
            shifts: [testDeliveryShift(id: "delivery_w28", year: 2026, month: 7, day: 9)],
            now: Date(timeIntervalSince1970: TimeInterval(testMillis(year: 2026, month: 7, day: 9)) / 1_000)
        )

        #expect(!window.isConsultaPhase)
        #expect(window.previousWeekKey == "2026-W27")
    }

    @Test func myOrderConsultaWindowUsesDeliveryCalendarOverrideWhenPresent() {
        let override = DeliveryCalendarOverride(
            weekKey: "2026-W28",
            deliveryDateMillis: testMillis(year: 2026, month: 7, day: 9),
            ordersBlockedDateMillis: testMillis(year: 2026, month: 7, day: 9),
            ordersOpenAtMillis: testMillis(year: 2026, month: 7, day: 9),
            ordersCloseAtMillis: testMillis(year: 2026, month: 7, day: 9),
            updatedBy: "test",
            updatedAtMillis: 0
        )
        let window = resolveMyOrderConsultaWindow(
            defaultDeliveryDayOfWeek: .wednesday,
            deliveryCalendarOverrides: [override],
            shifts: [testDeliveryShift(id: "delivery_w28", year: 2026, month: 7, day: 9)],
            now: Date(timeIntervalSince1970: TimeInterval(testMillis(year: 2026, month: 7, day: 9)) / 1_000)
        )

        #expect(window.isConsultaPhase)
        #expect(window.previousWeekKey == "2026-W27")
    }

    @Test func receivedOrdersViewModelDoesNotLoadForNonProducerOrOutsideWindow() async {
        let repository = InMemoryOrdersRepository()
        let nonProducer = member(id: "member_1", ecoCommitmentMode: .weekly)
        let nonProducerViewModel = makeReceivedOrdersViewModel(repository: repository, currentMember: nonProducer)
        await nonProducerViewModel.appear(
            context: receivedOrdersContext(
                currentMember: nonProducer,
                nowMillis: testMillis(year: 2026, month: 5, day: 11)
            )
        )
        #expect(nonProducerViewModel.loadState == .idle)

        let currentProducer = producer(id: "producer_even", parity: .even)
        let producerViewModel = makeReceivedOrdersViewModel(repository: repository, currentMember: currentProducer)
        await producerViewModel.appear(
            context: receivedOrdersContext(
                currentMember: currentProducer,
                nowMillis: testMillis(year: 2026, month: 5, day: 14)
            )
        )
        #expect(producerViewModel.loadState == .idle)
    }

    @Test func receivedOrdersViewModelLoadsSnapshotByProductAndMember() async {
        let repository = InMemoryOrdersRepository()
        let snapshot = receivedOrdersSnapshot(status: .read)
        await repository.setReceivedOrdersSnapshot(
            snapshot,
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

        guard case .loaded(let loadedSnapshot) = viewModel.loadState else {
            Issue.record("Expected loaded received orders snapshot")
            return
        }
        #expect(loadedSnapshot.byProductRows.first?.productName == "Tomates")
        #expect(loadedSnapshot.byProductRows.first?.quantityUnitLabel() == "cajas")
        #expect(loadedSnapshot.byMemberGroups.first?.consumerDisplayName == "Carmen")
        #expect(loadedSnapshot.byMemberGroups.first?.lines.first?.quantityUnitLabel() == "cajas")
        #expect(loadedSnapshot.generalTotal == 6.0)
    }

    @Test func receivedOrdersViewModelRejectsAnObsoleteEnvironmentResult() async throws {
        let repository = EnvironmentSwitchOrdersRepository(
            blockedCalls: [.receivedOrdersSnapshot(.develop)],
            receivedSnapshots: [
                .develop: receivedOrdersSnapshot(status: .unread),
                .production: receivedOrdersSnapshot(status: .prepared)
            ]
        )
        let nowMillis = testMillis(year: 2026, month: 5, day: 11)
        let currentProducer = producer(id: "producer_even", parity: .even)
        let viewModel = makeReceivedOrdersViewModel(
            repository: repository, nowMillis: nowMillis, currentMember: currentProducer
        )
        let obsoleteOperation = Task {
            await viewModel.appear(
                context: receivedOrdersContext(
                    currentMember: currentProducer,
                    nowMillis: nowMillis,
                    environment: .develop
                )
            )
        }
        defer { obsoleteOperation.cancel() }

        try await repository.waitForCallCount(1)
        authorizeOrdersSession(viewModel.sessionViewModel, currentMember: currentProducer, environment: .production)
        await viewModel.appear(
            context: receivedOrdersContext(
                currentMember: currentProducer,
                nowMillis: nowMillis,
                environment: .production
            )
        )
        await repository.resume(.receivedOrdersSnapshot(.develop))
        await obsoleteOperation.value

        guard case .loaded(let snapshot) = viewModel.loadState else {
            Issue.record("Expected the production received-orders snapshot to remain loaded")
            return
        }
        #expect(snapshot.byMemberGroups.first?.producerStatus == .prepared)
        #expect(
            await repository.recordedCalls() == [
                .receivedOrdersSnapshot(.develop),
                .receivedOrdersSnapshot(.production)
            ]
        )
    }

    @Test func receivedOrdersViewModelUpdatesProducerStatusAndMutatesLocalSnapshot() async {
        let repository = InMemoryOrdersRepository()
        await repository.setReceivedOrdersSnapshot(
            receivedOrdersSnapshot(status: .read),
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

        await viewModel.updateProducerStatus(orderId: "order_1", status: .prepared)

        guard case .loaded(let loadedSnapshot) = viewModel.loadState else {
            Issue.record("Expected loaded received orders snapshot")
            return
        }
        #expect(loadedSnapshot.byMemberGroups.first?.producerStatus == .prepared)
        #expect(viewModel.statusWriteFeedback == nil)
    }

    @Test func previewEnvironmentUsesInMemoryOrdersDependenciesAndSharesRootSession() {
        let environment = ReguertaAppEnvironment.preview()

        #expect(environment.accessRootViewModel.myOrderViewModel.sessionViewModel === environment.sessionViewModel)
        #expect(
            environment.accessRootViewModel.receivedOrdersViewModel.sessionViewModel === environment.sessionViewModel
        )
        #expect(environment.accessRootViewModel.myOrderViewModel.ordersRepository is InMemoryOrdersRepository)
        #expect(environment.accessRootViewModel.myOrderViewModel.cartStore is InMemoryMyOrderCartStore)
        #expect(environment.accessRootViewModel.receivedOrdersViewModel.ordersRepository is InMemoryOrdersRepository)
    }

}
