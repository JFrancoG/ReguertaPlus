enum EditorEcocestaPrice: Equatable {
    case loading
    case available(Int)
    case unavailable
    case loadFailed

    var cents: Int? {
        guard case .available(let cents) = self else { return nil }
        return cents
    }
}

enum CatalogEcocestaPrice {
    case uninitialized
    case available(Int)
    case unavailable
}

@MainActor
extension ProductsRouteViewModel {
    func loadCatalogEcocestaPrice(
        _ products: [Product],
        environment: SessionEnvironment
    ) async -> CatalogEcocestaPrice {
        guard products.contains(where: { $0.isEcoBasket && !$0.archived }) else { return .uninitialized }
        do {
            guard let schedule = try await ecocestaPricingRepository.schedule(environment: environment) else {
                return .uninitialized
            }
            return schedule.priceCents(for: nowMillisProvider().isoWeekKey).map(CatalogEcocestaPrice.available)
                ?? .unavailable
        } catch {
            return .unavailable
        }
    }

    func displayPrice(for product: Product) -> String? {
        guard product.isEcoBasket, !product.archived else { return nil }
        switch catalogEcocestaPrice {
        case .uninitialized: return nil
        case .available(let cents): return (Double(cents) / 100).euroCurrencyText()
        case .unavailable: return l10n("products.card.ecocesta_price_unavailable")
        }
    }

    func invalidateEditorEcocestaPrice() {
        editorPriceGeneration &+= 1
        editorEcocestaPrice = .loading
    }

    func refreshEditorEcocestaPrice() async {
        guard let context = authorizedSessionContext, isEditing, selectedContainerOption == .ecoBasket else { return }
        invalidateEditorEcocestaPrice()
        let generation = editorPriceGeneration
        let state: EditorEcocestaPrice
        do {
            let cents = try await loadEditorEcocestaPrice(context: context, nowMillis: nowMillisProvider())
            state = cents.map(EditorEcocestaPrice.available) ?? .unavailable
        } catch is CancellationError {
            return
        } catch {
            state = .loadFailed
        }
        guard !Task.isCancelled, isCurrentSession(context), generation == editorPriceGeneration,
              selectedContainerOption == .ecoBasket else { return }
        editorEcocestaPrice = state
    }

    func loadEditorEcocestaPrice(context: ProductsRouteSessionContext, nowMillis: Int64) async throws -> Int? {
        let environment = context.session.environment
        if let schedule = try await ecocestaPricingRepository.schedule(environment: environment) {
            return schedule.priceCents(for: nowMillis.isoWeekKey)
        }
        let allProducts = try await productRepository.allProducts(environment: environment)
        return EcocestaPriceSchedule.agreedLegacyPriceCents(in: allProducts)
    }

    func applyEcocestaOrderingPrices(
        _ products: [Product],
        weekKey: String,
        environment: SessionEnvironment
    ) async throws -> [Product] {
        guard products.contains(where: \.isEcoBasket),
              let schedule = try await ecocestaPricingRepository.schedule(environment: environment) else {
            return products
        }
        guard let cents = schedule.priceCents(for: weekKey) else {
            throw RepositoryError.invalidData(resource: "ecocestaPricing.effectivePrice")
        }
        return products.map { $0.withEcocestaPrice(Double(cents) / 100) }
    }
}
