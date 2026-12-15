import Foundation

private struct ProductSaveRequest {
    let context: ProductsRouteSessionContext
    let input: ProductSaveInput
    let newProductId: String
    let editorProductId: String?
    let editorPendingProductId: String?
    let editorRevision: UInt64
    let catalogVisitRevision: UInt64
}

struct ProductSaveFailure {
    let id: UInt64
    let context: ProductsRouteSessionContext
}

struct ProductSaveConfirmation {
    enum Kind: Equatable {
        case created
        case updated
    }

    let id: UInt64
    let productID: String
    let kind: Kind
    let context: ProductsRouteSessionContext
    let visitRevision: UInt64
}

@MainActor
extension ProductsRouteViewModel {
    func refreshCatalog(recoversInitialFailure: Bool = false) async {
        guard let context = authorizedSessionContext, context.session.member.canManageProductCatalog else {
            catalogRefreshGeneration &+= 1
            catalogProducts = []
            catalogLoadFailureID = nil
            isLoadingCatalog = false
            return
        }
        let session = context.session
        let visitRevision = productCatalogVisitRevision
        let refreshGeneration = beginCatalogRefresh()
        isLoadingCatalog = true
        defer { finishCatalogRefresh(refreshGeneration) }
        let products: [Product]
        do {
            products = try await performInitialLoadWithRecovery(
                enabled: recoversInitialFailure,
                shouldRetry: { self.isCurrentCatalogRefresh(context, generation: refreshGeneration) },
                operation: {
                    try await productRepository.products(
                        vendorId: session.member.id,
                        environment: session.environment
                    )
                }
            )
            try Task.checkCancellation()
        } catch is CancellationError {
            return
        } catch {
            guard !Task.isCancelled,
                  isCurrentCatalogRefresh(context, generation: refreshGeneration),
                  productCatalogVisitRevision == visitRevision else {
                return
            }
            catalogLoadFailureID = refreshGeneration
            return
        }
        let price = await loadCatalogEcocestaPrice(products, environment: session.environment)
        guard !Task.isCancelled, isCurrentCatalogRefresh(context, generation: refreshGeneration) else { return }
        catalogEcocestaPrice = price
        catalogProducts = products
        catalogLoadFailureID = nil
    }

    func retryCatalogLoad(failedOperationID: UInt64) async {
        guard catalogLoadFailureID == failedOperationID, !isLoadingCatalog, canManageCatalog else { return }
        await refreshCatalog()
    }

    func startCreating() {
        guard canManageCatalog else {
            showUnableSaveFeedback()
            return
        }
        invalidateEditorEcocestaPrice()
        cancelProductImageUpload()
        draft = ProductDraft()
        editingProductId = ""
        pendingNewProductId = productIDProvider()
        isUploadingImage = false
    }

    func startEditing(productId: String) {
        guard canManageCatalog else {
            showUnableSaveFeedback()
            return
        }
        guard let product = catalogProducts.first(where: { $0.id == productId }) else { return }
        invalidateEditorEcocestaPrice()
        cancelProductImageUpload()
        draft = product.toDraft()
        if product.isEcoBasket, selectedContainerOption == nil, canManageEcoBasket {
            selectContainer(.ecoBasket)
        }
        editingProductId = product.id
        pendingNewProductId = nil
        isUploadingImage = false
    }

    func updateDraft(
        _ update: (inout ProductDraft) -> Void
    ) {
        var updatedDraft = draft
        update(&updatedDraft)
        draft = updatedDraft
    }

    func clearEditor() {
        invalidateEditorEcocestaPrice()
        cancelProductImageUpload()
        draft = ProductDraft()
        editingProductId = nil
        pendingNewProductId = nil
        isUploadingImage = false
    }

    @discardableResult func save() async -> Bool {
        guard let request = prepareSaveRequest() else { return false }
        pendingProductSaveFailure = nil
        let saveOperationId = beginSaveOperation()
        defer { finishSaveOperation(saveOperationId) }

        guard await validateSaveRequest(request) else { return false }
        guard isCurrentEditor(request) else { return false }
        guard let saved = await persistProduct(for: request, saveOperationId: saveOperationId) else { return false }
        guard isCurrentSession(request.context) else { return false }
        applyConfirmedProductToCatalog(saved)
        guard isCurrentEditor(request) else { return false }
        finishEditorAfterSave(saved, request: request, saveOperationId: saveOperationId)
        return true
    }

    var productSaveConfirmation: ProductSaveConfirmation? {
        guard let confirmation = pendingProductSaveConfirmation, !isEditing,
              confirmation.visitRevision == productCatalogVisitRevision,
              isCurrentSession(confirmation.context) else { return nil }
        return confirmation
    }

    func acknowledgeProductSave(id: UInt64) {
        guard let confirmation = productSaveConfirmation, confirmation.id == id else { return }
        pendingProductSaveConfirmation = nil
        guard catalogProducts.contains(where: { $0.id == confirmation.productID }) else { return }
        highlightProduct(confirmation.productID)
    }

    var productSaveFailureID: UInt64? {
        guard isEditing, let failure = pendingProductSaveFailure, isCurrentSession(failure.context) else { return nil }
        return failure.id
    }

    func dismissProductSaveFailure(id: UInt64) {
        guard pendingProductSaveFailure?.id == id else { return }
        pendingProductSaveFailure = nil
    }

    func archive(productId: String) async {
        guard let context = authorizedSessionContext else { return }
        let session = context.session
        guard session.member.canManageProductCatalog else { return }
        guard activeSaveOperationId == nil, !isSaving else { return }
        guard let product = catalogProducts.first(where: { $0.id == productId }) else { return }
        let editorProductId = editingProductId
        let editorPendingProductId = pendingNewProductId
        let archiveEditorRevision = editorRevision
        let archiveVisitRevision = productCatalogVisitRevision

        let saveOperationId = beginSaveOperation()
        defer { finishSaveOperation(saveOperationId) }
        let archivedProduct: Product
        do {
            archivedProduct = try await productRepository.upsert(
                product: product.archivedCopy(nowMillis: nowMillisProvider()),
                environment: session.environment
            )
            try Task.checkCancellation()
        } catch is CancellationError {
            return
        } catch {
            if isCurrentSession(context),
               productCatalogVisitRevision == archiveVisitRevision,
               editorRevision == archiveEditorRevision {
                pendingProductArchiveFailure = ProductArchiveFailure(context: context)
            }
            return
        }
        guard isCurrentSession(context) else { return }
        applyConfirmedProductToCatalog(archivedProduct)
        if editingProductId == productId, isCurrentEditor(
            context,
            editingProductId: editorProductId,
            pendingProductId: editorPendingProductId,
            revision: archiveEditorRevision
        ) {
            clearEditor()
        }
        highlightProduct(productId)
    }

    func highlightProduct(_ productId: String) {
        cancelProductHighlight()
        highlightedProductId = productId
        let clock = productHighlightClock
        productHighlightTask = Task { @MainActor [weak self, clock] in
            do {
                try await clock.sleep(.milliseconds(1_600))
                try Task.checkCancellation()
            } catch {
                return
            }
            guard let self, highlightedProductId == productId else { return }
            highlightedProductId = nil
            productHighlightTask = nil
        }
    }

    func cancelProductHighlight() {
        productHighlightTask?.cancel()
        productHighlightTask = nil
    }

    func showUnableSaveFeedback() {
        feedbackCenter.show(AccessL10nKey.feedbackUnableSaveChanges)
    }

    func showUnableLoadFeedback() {
        feedbackCenter.show(AccessL10nKey.feedbackUnableLoadData)
    }

    func showCameraPermissionRequiredFeedback() {
        feedbackCenter.show(AccessL10nKey.feedbackCameraPermissionRequired)
    }

    func showCameraUnavailableFeedback() {
        feedbackCenter.show(AccessL10nKey.feedbackCameraUnavailable)
    }
}

@MainActor
private extension ProductsRouteViewModel {
    var canManageCatalog: Bool {
        authorizedSessionContext?.session.member.canManageProductCatalog == true
    }

    func prepareSaveRequest() -> ProductSaveRequest? {
        guard let context = authorizedSessionContext else { return nil }
        let session = context.session
        guard session.member.canManageProductCatalog else {
            showUnableSaveFeedback()
            return nil
        }
        guard activeSaveOperationId == nil, !isSaving, !isUploadingImage else { return nil }
        let existing = catalogProducts.first { $0.id == editingProductId }
        if let editingProductId, !editingProductId.isEmpty, existing == nil {
            showUnableSaveFeedback()
            return nil
        }
        var saveDraft = draft
        if saveDraft.isEcoBasket || ProductContainerOption.matching(name: saveDraft.packContainerName) == .ecoBasket {
            guard canManageEcoBasket, let cents = editorEcocestaPrice.cents else {
                showUnableSaveFeedback()
                return nil
            }
            saveDraft.price = (Double(cents) / 100).productUIDecimal
        }
        guard let input = resolveProductSaveInput(
            draft: saveDraft,
            existing: existing,
            nowMillis: nowMillisProvider()
        ) else {
            showUnableSaveFeedback()
            return nil
        }
        let newProductId = input.existing == nil ? resolvePendingNewProductId() : ""
        return ProductSaveRequest(
            context: context,
            input: input,
            newProductId: newProductId,
            editorProductId: editingProductId,
            editorPendingProductId: pendingNewProductId,
            editorRevision: editorRevision,
            catalogVisitRevision: productCatalogVisitRevision
        )
    }

    func validateSaveRequest(_ request: ProductSaveRequest) async -> Bool {
        let draft = request.input.draft
        guard draft.isEcoBasket || ProductContainerOption.matching(name: draft.packContainerName) == .ecoBasket else {
            return true
        }
        do {
            let cents = try await loadEditorEcocestaPrice(context: request.context, nowMillis: nowMillisProvider())
            try Task.checkCancellation()
            guard isCurrentEditor(request) else { return false }
            guard let cents, Double(cents) / 100 == request.input.price else {
                editorEcocestaPrice = cents.map(EditorEcocestaPrice.available) ?? .unavailable
                pendingProductSaveFailure = ProductSaveFailure(id: nextSaveOperationId, context: request.context)
                return false
            }
            return true
        } catch is CancellationError {
            return false
        } catch {
            if isCurrentEditor(request) {
                editorEcocestaPrice = .loadFailed
                pendingProductSaveFailure = ProductSaveFailure(id: nextSaveOperationId, context: request.context)
            }
            return false
        }
    }

    func persistProduct(for request: ProductSaveRequest, saveOperationId: UInt64) async -> Product? {
        do {
            let saved = try await productRepository.upsert(
                product: buildProductToSave(
                    sessionMember: request.context.session.member,
                    input: request.input,
                    newProductId: request.newProductId
                ),
                environment: request.context.session.environment
            )
            try Task.checkCancellation()
            return saved
        } catch is CancellationError {
            return nil
        } catch {
            if !Task.isCancelled,
               isCurrentEditor(request),
               productCatalogVisitRevision == request.catalogVisitRevision {
                pendingProductSaveFailure = ProductSaveFailure(id: saveOperationId, context: request.context)
            }
            return nil
        }
    }

    func isCurrentEditor(_ request: ProductSaveRequest) -> Bool {
        isCurrentEditor(
            request.context,
            editingProductId: request.editorProductId,
            pendingProductId: request.editorPendingProductId,
            revision: request.editorRevision
        )
    }

    func finishEditorAfterSave(_ saved: Product, request: ProductSaveRequest, saveOperationId: UInt64) {
        draft = ProductDraft()
        editingProductId = nil
        pendingNewProductId = nil
        guard request.catalogVisitRevision == productCatalogVisitRevision else { return }
        cancelProductHighlight()
        highlightedProductId = nil
        pendingProductSaveConfirmation = ProductSaveConfirmation(
            id: saveOperationId,
            productID: saved.id,
            kind: request.input.existing == nil ? .created : .updated,
            context: request.context,
            visitRevision: request.catalogVisitRevision
        )
    }

    func applyConfirmedProductToCatalog(_ product: Product) {
        catalogProducts.removeAll { $0.id == product.id }
        catalogProducts.append(product)
        catalogProducts.sort { lhs, rhs in
            if lhs.archived != rhs.archived {
                return !lhs.archived && rhs.archived
            }
            return lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
        }
    }

    func beginSaveOperation() -> UInt64 {
        nextSaveOperationId += 1
        activeSaveOperationId = nextSaveOperationId
        isSaving = true
        return nextSaveOperationId
    }

    func finishSaveOperation(_ operationId: UInt64) {
        guard activeSaveOperationId == operationId else { return }
        activeSaveOperationId = nil
        isSaving = false
    }

    func resolvePendingNewProductId() -> String {
        if let pendingNewProductId {
            return pendingNewProductId
        }
        let productId = productIDProvider()
        pendingNewProductId = productId
        return productId
    }

}
