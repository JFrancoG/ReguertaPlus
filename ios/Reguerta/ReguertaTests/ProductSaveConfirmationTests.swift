import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ProductSaveConfirmationTests {
    @Test func productsViewModelReusesStableIdAfterAmbiguousCreateFailure() async throws {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let repository = AmbiguousCreateProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        startTomatoDraft(in: viewModel)
        let originalDraft = viewModel.draft

        let firstAttempt = await viewModel.save()
        #expect(viewModel.productSaveConfirmation == nil)
        let draftAfterFirstAttempt = viewModel.draft
        let pendingIdAfterFirstAttempt = viewModel.pendingNewProductId
        let secondAttempt = await viewModel.save()

        #expect(firstAttempt == false)
        #expect(secondAttempt)
        #expect(repository.attemptedProductIds.count == 2)
        #expect(Set(repository.attemptedProductIds).count == 1)
        #expect(repository.storedProductCount == 1)
        #expect(draftAfterFirstAttempt == originalDraft)
        #expect(pendingIdAfterFirstAttempt?.isEmpty == false)
        #expect(!viewModel.isEditing)
        #expect(viewModel.highlightedProductId == nil)

        let confirmation = try #require(viewModel.productSaveConfirmation)
        #expect(confirmation.kind == .created)
        viewModel.acknowledgeProductSave(id: confirmation.id + 1)
        #expect(viewModel.productSaveConfirmation?.id == confirmation.id)
        #expect(viewModel.highlightedProductId == nil)

        viewModel.acknowledgeProductSave(id: confirmation.id)
        #expect(viewModel.productSaveConfirmation == nil)
        #expect(viewModel.highlightedProductId == pendingIdAfterFirstAttempt)
        #expect(repository.attemptedProductIds.count == 2)
        viewModel.cancelProductHighlight()
    }

    @Test(arguments: [true, false])
    func saveAcknowledgementExpiresWithItsSessionOrCatalogVisit(leavesCatalog: Bool) async throws {
        let currentProducer = producer(id: "producer_confirmation", parity: .even)
        let viewModel = await makeProductsViewModel(currentMember: currentProducer, members: [currentProducer])
        startTomatoDraft(in: viewModel)
        #expect(await viewModel.save())
        let confirmation = try #require(viewModel.productSaveConfirmation)

        if leavesCatalog {
            viewModel.leaveProductCatalogVisit()
        } else {
            viewModel.sessionViewModel.mode = .signedOut
        }
        viewModel.acknowledgeProductSave(id: confirmation.id)

        #expect(viewModel.productSaveConfirmation == nil)
        #expect(viewModel.highlightedProductId == nil)
    }

    @Test(arguments: [true, false])
    func confirmedSaveAfterLeavingTheCatalogDoesNotPresentAConfirmation(creating: Bool) async throws {
        let currentProducer = producer(id: "producer_create_previous_visit", parity: .even)
        let repository = SessionRevisionProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        if creating {
            startTomatoDraft(in: viewModel)
        } else {
            let existing = regularProduct(id: "tomato", vendorId: currentProducer.id, name: "Tomates")
            viewModel.catalogProducts = [existing]
            viewModel.startEditing(productId: existing.id)
            viewModel.updateDraft { $0.price = "3" }
        }
        let saveTask = Task { await viewModel.save() }
        defer {
            saveTask.cancel()
            repository.cancelAll()
        }
        try await repository.waitUntilSaveStarts()

        viewModel.leaveProductCatalogVisit()
        repository.completeSave()

        #expect(await saveTask.value)
        #expect(viewModel.catalogProducts.map(\.name) == ["Tomates"])
        #expect(viewModel.catalogProducts.map(\.price) == [3])
        #expect(!viewModel.isEditing)
        #expect(viewModel.productSaveConfirmation == nil)
        #expect(viewModel.highlightedProductId == nil)
    }

    @Test func editingAProductThatDisappearedDoesNotCreateOne() async {
        let currentProducer = producer(id: "producer_confirmation", parity: .even)
        let existing = regularProduct(id: "tomato", vendorId: currentProducer.id, name: "Tomates")
        let repository = ControlledProductRepository(items: [], rejectsReads: false)
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [existing]
        viewModel.startEditing(productId: existing.id)
        viewModel.updateDraft { $0.price = "3" }
        let draft = viewModel.draft
        viewModel.catalogProducts = []

        #expect(await viewModel.save() == false)
        #expect(repository.writeCount == 0)
        #expect(viewModel.productSaveConfirmation == nil)
        #expect(viewModel.editingProductId == existing.id)
        #expect(viewModel.draft == draft)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableSaveChanges)
    }

    private func startTomatoDraft(in viewModel: ProductsRouteViewModel) {
        viewModel.startCreating()
        viewModel.updateDraft { draft in
            draft.name = "Tomates"
            draft.price = "3"
            draft.unitName = "unidad"
            draft.unitPlural = "unidades"
        }
    }
}
