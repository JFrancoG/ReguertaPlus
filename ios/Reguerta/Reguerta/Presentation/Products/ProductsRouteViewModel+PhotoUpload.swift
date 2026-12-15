import Foundation

struct ProductPhotoUploadFailure {
    let id: UInt64
    let context: ProductsRouteSessionContext
}

extension ProductsRouteViewModel {
    func uploadImage(_ imageData: Data) async {
        guard isEditing, let context = authorizedSessionContext else { return }
        let session = context.session
        guard session.member.canManageProductCatalog else {
            showUnableSaveFeedback()
            return
        }
        guard activeUploadOperationId == nil, !isUploadingImage, !isSaving else { return }

        pendingProductPhotoUploadFailure = nil
        nextUploadOperationId += 1
        let uploadOperationId = nextUploadOperationId
        activeUploadOperationId = uploadOperationId
        isUploadingImage = true
        let editorProductId = editingProductId
        let editorPendingProductId = pendingNewProductId
        let uploadEditorRevision = editorRevision
        let uploadVisitRevision = productCatalogVisitRevision
        defer { finishUploadOperation(uploadOperationId) }
        let entityId = editingProductId?.isEmpty == false ? editingProductId : nil
        let request = ImageUploadRequest(
            environment: session.environment,
            ownerId: session.member.id,
            namespace: .products,
            entityId: entityId,
            nameHint: draft.name
        )

        do {
            let uploaded = try await performProductImageUpload(imageData: imageData, request: request)
            try Task.checkCancellation()
            guard isCurrentEditor(
                context,
                editingProductId: editorProductId,
                pendingProductId: editorPendingProductId,
                revision: uploadEditorRevision
            ) else { return }
            draft.productImageUrl = uploaded.downloadURL
        } catch is CancellationError {
            return
        } catch {
            guard !Task.isCancelled, activeUploadOperationId == uploadOperationId,
                  productCatalogVisitRevision == uploadVisitRevision,
                  isCurrentEditor(
                      context,
                      editingProductId: editorProductId,
                      pendingProductId: editorPendingProductId,
                      revision: uploadEditorRevision
                  ) else {
                return
            }
            pendingProductPhotoUploadFailure = ProductPhotoUploadFailure(id: uploadOperationId, context: context)
        }
    }

    var productPhotoUploadFailureID: UInt64? {
        guard isEditing, let failure = pendingProductPhotoUploadFailure, isCurrentSession(failure.context) else {
            return nil
        }
        return failure.id
    }

    func dismissProductPhotoUploadFailure(id: UInt64) {
        guard productPhotoUploadFailureID == id else { return }
        pendingProductPhotoUploadFailure = nil
    }

    func clearImage() {
        updateDraft { draft in
            draft.productImageUrl = ""
        }
    }

    func cancelProductImageUpload() {
        let uploadTask = productImageUploadTask
        productImageUploadTask = nil
        activeUploadOperationId = nil
        isUploadingImage = false
        uploadTask?.cancel()
    }
}

private extension ProductsRouteViewModel {
    func finishUploadOperation(_ operationId: UInt64) {
        guard activeUploadOperationId == operationId else { return }
        productImageUploadTask = nil
        activeUploadOperationId = nil
        isUploadingImage = false
    }

    func performProductImageUpload(imageData: Data, request: ImageUploadRequest) async throws -> ImageUploadResult {
        let imagePipelineManager = imagePipelineManager
        let uploadTask = Task { @concurrent in
            try await imagePipelineManager.processAndUpload(imageData: imageData, request: request)
        }
        productImageUploadTask = uploadTask
        return try await withTaskCancellationHandler {
            try await uploadTask.value
        } onCancel: {
            uploadTask.cancel()
        }
    }
}
