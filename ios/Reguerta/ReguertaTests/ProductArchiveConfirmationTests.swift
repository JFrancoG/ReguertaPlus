import Testing

@testable import Reguerta

@MainActor
struct ProductArchiveConfirmationTests {
    @Test(arguments: [false, true])
    func rejectedArchivePreservesTheCatalogAndOnlyNotifiesItsOriginalVisit(leavesVisit: Bool) async throws {
        let currentProducer = producer(id: "producer", parity: .even)
        let lettuce = regularProduct(id: "lettuce", vendorId: currentProducer.id, name: "Lechugas")
        let tomato = regularProduct(id: "tomato", vendorId: currentProducer.id, name: "Tomates")
        let repository = SessionRevisionProductRepository(rejectsSave: true)
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [lettuce, tomato]
        viewModel.highlightedProductId = tomato.id
        viewModel.requestProductArchive(productId: lettuce.id)
        let confirmation = try #require(viewModel.productArchiveConfirmation)

        let attempt = Task { await viewModel.confirmProductArchive(id: confirmation.id) }
        defer {
            attempt.cancel()
            repository.cancelAll()
        }
        try await repository.waitUntilSaveStarts()
        if leavesVisit {
            viewModel.leaveProductCatalogVisit()
        }
        repository.completeSave()
        await attempt.value

        #expect(viewModel.activeProducts == [lettuce, tomato])
        #expect(viewModel.archivedProducts.isEmpty)
        #expect(viewModel.highlightedProductId == tomato.id)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.productArchiveConfirmation == nil)
        if leavesVisit {
            #expect(viewModel.productArchiveFailureID == nil)
        } else {
            let failureID = try #require(viewModel.productArchiveFailureID)
            viewModel.dismissProductArchiveFailure(id: failureID)
            #expect(viewModel.productArchiveFailureID == nil)
        }
        viewModel.requestProductArchive(productId: lettuce.id)
        #expect(viewModel.productArchiveConfirmation?.name == "Lechugas")
    }

    @Test func cancellationKeepsTheCatalogAndConfirmationCommitsOnce() async throws {
        let currentProducer = producer(id: "producer", parity: .even)
        let lettuce = regularProduct(id: "lettuce", vendorId: currentProducer.id, name: "Lechugas")
        let tomato = regularProduct(id: "tomato", vendorId: currentProducer.id, name: "Tomates")
        let repository = RecordingProductsMutationRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [lettuce, tomato]

        viewModel.requestProductArchive(productId: lettuce.id)
        let cancelled = try #require(viewModel.productArchiveConfirmation)
        #expect(cancelled.name == "Lechugas")
        #expect(repository.upsertCount == 0)
        viewModel.dismissProductArchive(id: cancelled.id)
        #expect(viewModel.productArchiveConfirmation == nil)
        #expect(viewModel.activeProducts == [lettuce, tomato])

        viewModel.requestProductArchive(productId: lettuce.id)
        let confirmation = try #require(viewModel.productArchiveConfirmation)
        await viewModel.confirmProductArchive(id: cancelled.id)
        #expect(repository.upsertCount == 0)

        await viewModel.confirmProductArchive(id: confirmation.id)
        await viewModel.confirmProductArchive(id: confirmation.id)
        #expect(repository.upsertCount == 1)
        #expect(viewModel.productArchiveConfirmation == nil)
        #expect(viewModel.activeProducts == [tomato])
        #expect(viewModel.archivedProducts.map(\.id) == [lettuce.id])
    }

    @Test func changedSessionOrArchivedProductCannotUseAnOpenConfirmation() async throws {
        let currentProducer = producer(id: "producer", parity: .even)
        let lettuce = regularProduct(id: "lettuce", vendorId: currentProducer.id, name: "Lechugas")
        let repository = RecordingProductsMutationRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [lettuce]
        viewModel.requestProductArchive(productId: lettuce.id)
        let confirmation = try #require(viewModel.productArchiveConfirmation)

        viewModel.catalogProducts = [lettuce.archivedCopy(nowMillis: 5)]
        await viewModel.confirmProductArchive(id: confirmation.id)
        #expect(repository.upsertCount == 0)

        viewModel.catalogProducts = [lettuce]
        #expect(viewModel.productArchiveConfirmation == nil)
        viewModel.requestProductArchive(productId: lettuce.id)
        let successor = try #require(viewModel.productArchiveConfirmation)
        viewModel.sessionViewModel.mode = .signedOut
        await viewModel.confirmProductArchive(id: successor.id)
        #expect(repository.upsertCount == 0)
        #expect(viewModel.productArchiveConfirmation == nil)
    }
}
