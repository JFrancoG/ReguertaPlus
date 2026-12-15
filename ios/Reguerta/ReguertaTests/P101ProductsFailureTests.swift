import Foundation
import Testing

@testable import Reguerta

@MainActor
struct P101ProductsFailureTests {
    @Test func productsViewModelPreservesCatalogWhenRefreshFails() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let originalProduct = regularProduct(
            id: "tomato",
            vendorId: currentProducer.id,
            name: "Tomates"
        )
        let repository = ControlledProductRepository(
            items: [originalProduct],
            rejectsReads: true
        )
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [originalProduct]

        await viewModel.refreshCatalog()

        #expect(viewModel.catalogProducts == [originalProduct])
        #expect(viewModel.isLoadingCatalog == false)
        #expect(viewModel.catalogLoadFailureID != nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test(arguments: [true, false])
    func catalogRetryReplacesTheFailureWithTheReadResult(_ hasProducts: Bool) async throws {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let product = regularProduct(id: "tomato", vendorId: currentProducer.id, name: "Tomates")
        let expected = hasProducts ? [product] : []
        let repository = ControlledProductRepository(items: expected, rejectsReads: true)
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )

        await viewModel.refreshCatalog()
        let firstFailureID = try #require(viewModel.catalogLoadFailureID)
        #expect(viewModel.catalogProducts.isEmpty)
        #expect(viewModel.feedbackCenter.messageKey == nil)

        viewModel.leaveProductCatalogVisit()
        await viewModel.retryCatalogLoad(failedOperationID: firstFailureID)
        #expect(repository.readCount == 1)

        await viewModel.refreshCatalog()
        let currentFailureID = try #require(viewModel.catalogLoadFailureID)
        repository.rejectsReads = false
        await viewModel.retryCatalogLoad(failedOperationID: firstFailureID)
        #expect(repository.readCount == 2)

        await viewModel.retryCatalogLoad(failedOperationID: currentFailureID)
        await viewModel.retryCatalogLoad(failedOperationID: currentFailureID)
        #expect(repository.readCount == 3)
        #expect(viewModel.catalogProducts == expected)
        #expect(viewModel.catalogLoadFailureID == nil)
        #expect(viewModel.isLoadingCatalog == false)
    }

    @Test func productsViewModelDoesNotShowFailureFeedbackForCancelledRefresh() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let originalProduct = regularProduct(
            id: "tomato",
            vendorId: currentProducer.id,
            name: "Tomates"
        )
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: CancellingProductRepository()
        )
        viewModel.catalogProducts = [originalProduct]

        await viewModel.refreshCatalog()

        #expect(viewModel.catalogProducts == [originalProduct])
        #expect(viewModel.isLoadingCatalog == false)
        #expect(viewModel.catalogLoadFailureID == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test(arguments: [false, true])
    func productsViewModelCompletesConfirmedEditWithoutReadBack(archived: Bool) async throws {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let activeProduct = regularProduct(id: "tomato", vendorId: currentProducer.id, name: "Tomates")
        let originalProduct = archived ? activeProduct.archivedCopy(nowMillis: 1_000) : activeProduct
        let repository = ControlledProductRepository(
            items: [originalProduct],
            rejectsReads: true
        )
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [originalProduct]
        viewModel.startEditing(productId: originalProduct.id)
        viewModel.updateDraft { $0.name = "Tomates cherry" }

        let saved = await viewModel.save()

        #expect(saved)
        #expect(viewModel.editingProductId == nil)
        #expect(viewModel.draft == ProductDraft())
        #expect(viewModel.catalogProducts.first?.name == "Tomates cherry")
        #expect(viewModel.catalogProducts.first?.archived == archived)
        #expect(viewModel.highlightedProductId == nil)
        let confirmation = try #require(viewModel.productSaveConfirmation)
        #expect(confirmation.kind == .updated)
        viewModel.acknowledgeProductSave(id: confirmation.id)
        #expect(viewModel.productSaveConfirmation == nil)
        #expect(viewModel.highlightedProductId == originalProduct.id)
        #expect(repository.readCount == 0)
        viewModel.cancelProductHighlight()
    }

    @Test func productsViewModelCompletesConfirmedArchiveWithoutReadBack() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let product = regularProduct(id: "tomato", vendorId: currentProducer.id, name: "Tomates")
        let repository = ControlledProductRepository(items: [product], rejectsReads: true)
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [product]

        await viewModel.archive(productId: product.id)

        #expect(viewModel.activeProducts.isEmpty)
        #expect(viewModel.archivedProducts.map(\.id) == [product.id])
        #expect(repository.readCount == 0)
    }

    @Test func productsViewModelPreservesOrderingSnapshotWhenCommitmentReadFails() async {
        let currentMember = member(id: "member_1", ecoCommitmentMode: .weekly)
        let producer = producer(id: "producer_even", parity: .even)
        let product = regularProduct(id: "visible", vendorId: producer.id, name: "Visible")
        let commitment = seasonalCommitment(productId: product.id, fixedQtyPerOfferedWeek: 1)
        let viewModel = await makeProductsViewModel(
            currentMember: currentMember,
            members: [currentMember, producer],
            productRepository: InMemoryProductRepository(items: [product]),
            seasonalCommitmentRepository: RejectingSeasonalCommitmentRepository(),
            nowMillis: testMillis(year: 2026, month: 5, day: 14)
        )
        viewModel.myOrderProducts = [product]
        viewModel.myOrderSeasonalCommitments = [commitment]
        viewModel.hasLoadedOrderingProducts = true

        await viewModel.refreshOrderingProducts()

        #expect(viewModel.myOrderProducts == [product])
        #expect(viewModel.myOrderSeasonalCommitments == [commitment])
        #expect(viewModel.hasLoadedOrderingProducts)
        #expect(viewModel.isLoadingOrderingProducts == false)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableLoadData)
    }

    @Test(arguments: [true, false], [true, false])
    func catalogDialogReflectsWriteResultDespiteReadFailure(_ wasVisible: Bool, _ acceptsUpdate: Bool) async throws {
        let currentProducer = producer(id: "producer_even", parity: .even).copy(producerCatalogEnabled: wasVisible)
        let memberRepository = VisibilityUpdateMemberRepository(member: currentProducer, acceptsUpdate: acceptsUpdate)
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            memberRepository: memberRepository
        )

        let settingsVisit = viewModel.catalogVisibilitySettingsVisitRevision
        await viewModel.setVacationModeEnabled(wasVisible, settingsVisit: settingsVisit)

        guard case .authorized(let session) = viewModel.sessionViewModel.mode else {
            Issue.record("Expected authorized session")
            return
        }
        let expectedVisibility = acceptsUpdate ? !wasVisible : wasVisible
        #expect(session.member.producerCatalogEnabled == expectedVisibility)
        #expect(viewModel.currentMember?.producerCatalogEnabled == expectedVisibility)
        #expect(viewModel.isUpdatingCatalogVisibility == false)
        let expectedOutcome: CatalogVisibilityConfirmation.Outcome = if acceptsUpdate {
            .saved(catalogEnabled: expectedVisibility)
        } else {
            .failed(requestedCatalogEnabled: !wasVisible)
        }
        let confirmation = try #require(viewModel.visibleCatalogVisibilityConfirmation)
        #expect(confirmation.outcome == expectedOutcome)
        let expectedFeedback = acceptsUpdate ? AccessL10nKey.feedbackUnableLoadData : nil
        #expect(viewModel.feedbackCenter.messageKey == expectedFeedback)

        if !acceptsUpdate {
            viewModel.dismissCatalogVisibilityConfirmation(id: confirmation.id)
            #expect(viewModel.visibleCatalogVisibilityConfirmation == nil)
            #expect(viewModel.currentMember?.producerCatalogEnabled == wasVisible)
            #expect(viewModel.isUpdatingCatalogVisibility == false)
        }
    }

    @Test func reactivationOutsideSettingsKeepsGenericSaveError() async {
        let producer = producer(id: "producer_even", parity: .even).copy(producerCatalogEnabled: false)
        let repository = VisibilityUpdateMemberRepository(member: producer, acceptsUpdate: false)
        let viewModel = await makeProductsViewModel(
            currentMember: producer,
            members: [producer],
            memberRepository: repository
        )

        await viewModel.setVacationModeEnabled(false)

        #expect(viewModel.currentMember?.producerCatalogEnabled == false)
        #expect(viewModel.visibleCatalogVisibilityConfirmation == nil)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableSaveChanges)
    }
}

extension P101ProductsFailureTests {
    @Test func staleSaveFromPreviousLoginPublishesNothing() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let repository = SuspendedProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.startCreating()
        viewModel.updateDraft { draft in
            draft.name = "Tomates"
            draft.price = "3"
            draft.unitName = "unidad"
            draft.unitPlural = "unidades"
        }

        let saveTask = Task { await viewModel.save() }
        await repository.waitUntilWriteStarts()
        viewModel.sessionViewModel.mode = .signedOut
        viewModel.handleSessionModeChange(.signedOut)
        let reloggedSession = AuthorizedSession(
            principal: AuthPrincipal(
                uid: "auth_\(currentProducer.id)",
                email: currentProducer.normalizedEmail
            ),
            authenticatedMember: currentProducer,
            member: currentProducer,
            members: [currentProducer],
            environment: .develop
        )
        viewModel.sessionViewModel.mode = .authorized(reloggedSession)
        viewModel.handleSessionModeChange(.authorized(reloggedSession))
        repository.completeWrite()

        #expect(await saveTask.value == false)
        #expect(viewModel.catalogProducts.isEmpty)
        #expect(viewModel.draft == ProductDraft())
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test func sameIdentityAuthRefreshDoesNotInvalidateConfirmedSave() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let repository = SuspendedProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.startCreating()
        viewModel.updateDraft { draft in
            draft.name = "Tomates"
            draft.price = "3"
            draft.unitName = "unidad"
            draft.unitPlural = "unidades"
        }

        let saveTask = Task { await viewModel.save() }
        await repository.waitUntilWriteStarts()
        _ = viewModel.sessionViewModel.invalidateSessionOperation()
        repository.completeWrite()

        #expect(await saveTask.value)
        #expect(viewModel.catalogProducts.map(\.name) == ["Tomates"])
        #expect(viewModel.isSaving == false)
    }

    @Test func cancelledNonCooperativeSavePreservesDraftAndPublishesNothing() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let repository = SuspendedProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.startCreating()
        configureValidDraft(in: viewModel, name: "Tomates")
        let originalDraft = viewModel.draft

        let saveTask = Task { await viewModel.save() }
        await repository.waitUntilWriteStarts()
        saveTask.cancel()
        repository.completeWrite()

        #expect(await saveTask.value == false)
        #expect(viewModel.catalogProducts.isEmpty)
        #expect(viewModel.draft == originalDraft)
        #expect(viewModel.isSaving == false)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test func confirmedOldEditorSaveUpdatesCatalogWithoutClobberingNewEditor() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let firstProduct = regularProduct(id: "first", vendorId: currentProducer.id, name: "Primero")
        let secondProduct = regularProduct(id: "second", vendorId: currentProducer.id, name: "Segundo")
        let repository = SuspendedProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [firstProduct, secondProduct]
        viewModel.startEditing(productId: firstProduct.id)
        viewModel.updateDraft { $0.name = "Primero guardado" }

        let saveTask = Task { await viewModel.save() }
        await repository.waitUntilWriteStarts()
        viewModel.startEditing(productId: secondProduct.id)
        let secondDraft = viewModel.draft
        repository.completeWrite()

        #expect(await saveTask.value == false)
        #expect(viewModel.catalogProducts.first { $0.id == firstProduct.id }?.name == "Primero guardado")
        #expect(viewModel.editingProductId == secondProduct.id)
        #expect(viewModel.draft == secondDraft)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test func confirmedSavePreservesNewerDraftRevisionForSameProduct() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let product = regularProduct(id: "first", vendorId: currentProducer.id, name: "Primero")
        let repository = SuspendedProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository
        )
        viewModel.catalogProducts = [product]
        viewModel.startEditing(productId: product.id)
        viewModel.updateDraft { $0.name = "Versión enviada" }

        let saveTask = Task { await viewModel.save() }
        await repository.waitUntilWriteStarts()
        viewModel.updateDraft { $0.name = "Versión más nueva" }
        let newerDraft = viewModel.draft
        let secondAttempt = await viewModel.save()
        repository.completeWrite()

        #expect(await saveTask.value == false)
        #expect(secondAttempt == false)
        #expect(repository.writeCount == 1)
        #expect(viewModel.catalogProducts.first?.name == "Versión enviada")
        #expect(viewModel.editingProductId == product.id)
        #expect(viewModel.draft == newerDraft)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test func staleUploadCleanupDoesNotClobberNewerDraftOrBlockEditor() async {
        let currentProducer = producer(id: "producer_even", parity: .even)
        let pipeline = SuspendedImagePipelineManager()
        let repository = ControlledProductRepository(items: [], rejectsReads: false)
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            productRepository: repository,
            imagePipelineManager: pipeline
        )
        viewModel.startCreating()
        viewModel.updateDraft { draft in
            draft.name = "Tomates"
            draft.price = "3"
            draft.unitName = "unidad"
            draft.unitPlural = "unidades"
        }

        let uploadTask = Task { await viewModel.uploadImage(Data([1, 2, 3])) }
        await pipeline.waitUntilUploadStarts()
        guard let refreshedSession = viewModel.currentSession else {
            Issue.record("Expected authorized session")
            return
        }
        viewModel.handleSessionModeChange(.authorized(refreshedSession))
        #expect(viewModel.isUploadingImage)
        viewModel.updateDraft { $0.name = "Tomates nuevos" }
        await viewModel.uploadImage(Data([4, 5, 6]))
        let saveWhileUploading = await viewModel.save()
        await pipeline.completeUpload(downloadURL: "https://cdn.reguerta.test/old.jpg")
        await uploadTask.value

        #expect(await pipeline.uploadCount == 1)
        #expect(saveWhileUploading == false)
        #expect(repository.writeCount == 0)
        #expect(viewModel.isUploadingImage == false)
        #expect(viewModel.draft.name == "Tomates nuevos")
        #expect(viewModel.draft.productImageUrl.isEmpty)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test func newIdentityCanSaveWhileOldIdentityWriteRemainsSuspended() async {
        let oldProducer = producer(id: "producer_old", parity: .even)
        let newProducer = producer(id: "producer_new", parity: .odd)
        let repository = MultiSuspendedProductRepository()
        let viewModel = await makeProductsViewModel(
            currentMember: oldProducer,
            members: [oldProducer],
            productRepository: repository
        )
        viewModel.startCreating()
        configureValidDraft(in: viewModel, name: "Producto antiguo")

        let oldSaveTask = Task { await viewModel.save() }
        await repository.waitUntilWriteCount(1)

        let newSession = AuthorizedSession(
            principal: AuthPrincipal(uid: "auth_\(newProducer.id)", email: newProducer.normalizedEmail),
            authenticatedMember: newProducer,
            member: newProducer,
            members: [newProducer],
            environment: .develop
        )
        viewModel.sessionViewModel.mode = .authorized(newSession)
        viewModel.handleSessionModeChange(.authorized(newSession))
        viewModel.startCreating()
        configureValidDraft(in: viewModel, name: "Producto nuevo")
        let newProductId = viewModel.pendingNewProductId

        let newSaveTask = Task { await viewModel.save() }
        await repository.waitUntilWriteCount(2)
        repository.completeWrite(at: 1)
        #expect(await newSaveTask.value)
        repository.completeWrite(at: 0)
        #expect(await oldSaveTask.value == false)

        #expect(viewModel.catalogProducts.map(\.id) == [newProductId])
        #expect(viewModel.isSaving == false)
        #expect(viewModel.isUploadingImage == false)
        #expect(viewModel.isUpdatingCatalogVisibility == false)
    }

    private func configureValidDraft(in viewModel: ProductsRouteViewModel, name: String) {
        viewModel.updateDraft { draft in
            draft.name = name
            draft.price = "3"
            draft.unitName = "unidad"
            draft.unitPlural = "unidades"
        }
    }
}
