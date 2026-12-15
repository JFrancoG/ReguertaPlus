import Foundation

struct ProductArchiveCandidate {
    let id = UUID()
    let productID: String
    let context: ProductsRouteSessionContext
}

struct ProductArchiveFailure {
    let id = UUID()
    let context: ProductsRouteSessionContext
}

extension ProductsRouteViewModel {
    var productArchiveFailureID: UUID? {
        guard let failure = pendingProductArchiveFailure, isCurrentSession(failure.context), !isEditing else {
            return nil
        }
        return failure.id
    }

    var productArchiveConfirmation: (id: UUID, name: String)? {
        guard let candidate = pendingProductArchive,
              isCurrentSession(candidate.context),
              let product = activeProductForArchive(id: candidate.productID, context: candidate.context) else {
            return nil
        }
        return (candidate.id, product.name)
    }

    func requestProductArchive(productId: String) {
        guard let context = authorizedSessionContext,
              activeProductForArchive(id: productId, context: context) != nil else { return }
        pendingProductArchive = ProductArchiveCandidate(productID: productId, context: context)
    }

    func dismissProductArchive(id: UUID? = nil) {
        if let id, pendingProductArchive?.id != id {
            return
        }
        pendingProductArchive = nil
    }

    func dismissProductArchiveFailure(id: UUID) {
        guard pendingProductArchiveFailure?.id == id else { return }
        pendingProductArchiveFailure = nil
    }

    func leaveProductCatalogVisit() {
        productCatalogVisitRevision &+= 1
        catalogLoadFailureID = nil
        dismissProductArchive()
        pendingProductArchiveFailure = nil
        pendingProductSaveFailure = nil
        pendingProductPhotoUploadFailure = nil
        pendingProductSaveConfirmation = nil
    }

    func confirmProductArchive(id: UUID) async {
        guard let candidate = pendingProductArchive, candidate.id == id else { return }
        let isValid = productArchiveConfirmation != nil
        pendingProductArchive = nil
        guard isValid else { return }
        await archive(productId: candidate.productID)
    }

    func invalidateProductArchiveIfUnavailable() {
        guard let candidate = pendingProductArchive,
              activeProductForArchive(id: candidate.productID, context: candidate.context) == nil else { return }
        dismissProductArchive(id: candidate.id)
    }

    private func activeProductForArchive(id: String, context: ProductsRouteSessionContext) -> Product? {
        let member = context.session.member
        guard member.canManageProductCatalog, !isEditing, !isSaving else { return nil }
        return catalogProducts.first { $0.id == id && $0.vendorId == member.id && !$0.archived }
    }
}
