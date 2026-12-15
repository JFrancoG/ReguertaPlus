import Foundation

extension MyOrderRouteViewModel {
    func appear(context newContext: MyOrderRouteContext) async {
        let operation = beginContextOperation(newContext)
        if restoredCartStorageKey != operation.context.cartStorageKey {
            await restoreCartState(
                storageKey: operation.context.cartStorageKey,
                contextOperation: operation
            )
            guard !Task.isCancelled, isCurrent(operation) else { return }
        }
        sanitizeSelectedStateForCurrentProducts()
        await loadPreviousOrderIfNeeded(contextOperation: operation)
        guard !Task.isCancelled, isCurrent(operation) else { return }
        await loadProducerStatusesIfNeeded(contextOperation: operation)
    }

    func clearSearch() {
        searchQuery = ""
    }

    func toggleCart() {
        guard selectedUnits > 0, !isReadOnlyMode else { return }
        isCartVisible.toggle()
    }

    func handleCartOpenRequest(_ requestCount: Int) {
        guard requestCount > 0 else { return }
        toggleCart()
    }

    func closeCartOverlay() {
        if isReadOnlyConfirmedView {
            isViewingConfirmedOrder = false
        }
        isCartVisible = false
    }

    func resetCartOverlayForRouteEntry() {
        isCartVisible = false
    }

    func editConfirmedOrder() {
        isViewingConfirmedOrder = false
    }

    /// Closes an unchanged edit and its cart overlay so the shell can show the saved order.
    func returnToConfirmedOrderIfUnchanged() -> Bool {
        guard hasConfirmedOrder,
              !hasPendingConfirmedEdits,
              !isReadOnlyMode,
              !context.isLoading,
              !isSubmittingCheckout,
              checkoutAlert == nil else { return false }
        isViewingConfirmedOrder = true
        isCartVisible = false
        return true
    }

    func retryPreviousOrder() async {
        let operation = captureContextOperation()
        let targetWeekKey = operation.context.consultaWindow.isConsultaPhase
            ? operation.context.consultaWindow.previousWeekKey
            : operation.context.currentWeekKey
        await loadPreviousWeekOrderState(previousWeekKey: targetWeekKey, contextOperation: operation)
    }

    func validateCheckout() async {
        let validation = validateMyOrderCheckout(
            currentMember: currentMember,
            members: members,
            products: context.products,
            seasonalCommitments: seasonalCommitments,
            selectedQuantities: selectedQuantities,
            selectedEcoBasketOptions: selectedEcoBasketOptions,
            currentWeekParity: currentWeekParity
        )
        if let alert = checkoutAlertForValidation(validation) {
            checkoutAlert = alert
            return
        }
        await submitValidatedCheckout()
    }

    func dismissCheckoutAlert() {
        checkoutAlert = nil
    }

    func acknowledgeCheckoutSuccess() {
        checkoutAlert = nil
        isCartVisible = false
    }

    func selectEcoBasketOption(productId: String, option: String) {
        guard option == ecoBasketOptionPickup || option == ecoBasketOptionNoPickup else { return }
        selectedEcoBasketOptions[productId] = option
        persistCurrentCartSnapshotSoon()
    }

    func increase(_ product: Product) {
        guard !isReadOnlyMode else { return }
        let currentQuantity = selectedQuantities[product.id, default: 0]
        guard canIncrease(product: product, currentQuantity: currentQuantity) else { return }
        selectedQuantities[product.id] = currentQuantity == 0
            ? product.minimumSelectionCount
            : currentQuantity + 1
        if product.isEcoBasket, selectedEcoBasketOptions[product.id] == nil {
            selectedEcoBasketOptions[product.id] = ecoBasketOptionPickup
        }
        persistCurrentCartSnapshotSoon()
    }

    func decrease(_ product: Product) {
        guard !isReadOnlyMode else { return }
        let currentQuantity = selectedQuantities[product.id, default: 0]
        guard currentQuantity > 0 else { return }
        if currentQuantity <= product.minimumSelectionCount {
            selectedQuantities.removeValue(forKey: product.id)
            if product.isEcoBasket {
                selectedEcoBasketOptions.removeValue(forKey: product.id)
            }
        } else {
            selectedQuantities[product.id] = currentQuantity - 1
        }
        if selectedQuantities.isEmpty {
            isCartVisible = false
        }
        persistCurrentCartSnapshotSoon()
    }

    func packContainerLine(for product: Product, locale: Locale = reguertaPresentationLocale()) -> String {
        var components: [String] = []
        if let container = product.packContainerName?.trimmingCharacters(in: .whitespacesAndNewlines),
           !container.isEmpty {
            if let packContainerQty = product.packContainerQty, packContainerQty.isFinite, packContainerQty > 1 {
                components.append(packContainerQty.myOrderUiDecimal(locale: locale))
                let plural = product.packContainerPlural?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                components.append(plural.isEmpty ? container : plural)
            } else {
                components.append(container)
            }
        }

        let abbreviation = product.unitAbbreviation?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let unitName = product.unitName.trimmingCharacters(in: .whitespacesAndNewlines)
        let unitPlural = product.unitPlural.trimmingCharacters(in: .whitespacesAndNewlines)
        let measureName = abs(product.unitQty - 1) < 0.000_1 ? unitName : unitPlural
        let measure = [abbreviation, measureName, unitName].first { !$0.isEmpty }
        if let measure {
            components.append(product.unitQty.myOrderUiDecimal(locale: locale))
            components.append(measure)
        }
        return components.joined(separator: " ")
    }

    func catalogProductCopy(
        for product: Product,
        locale: Locale = reguertaPresentationLocale()
    ) -> (description: String?, packagingLine: String) {
        let packagingLine = packContainerLine(for: product, locale: locale)
        let description = product.description.trimmingCharacters(in: .whitespacesAndNewlines)
        let descriptionWords = description.split(whereSeparator: \.isWhitespace).joined(separator: " ")
        let packagingWords = packagingLine.split(whereSeparator: \.isWhitespace).joined(separator: " ")
        let isDuplicate = descriptionWords.caseInsensitiveCompare(packagingWords) == .orderedSame
        return (description.isEmpty || isDuplicate ? nil : description, packagingLine)
    }

    func finiteStockLimit(for product: Product) -> Int? {
        guard product.stockMode == .finite else { return nil }
        let stock = max(0, product.stockQty ?? 0)
        return product.pricingMode == .weight
            ? boundedProductUnitCount((stock / product.effectiveWeightStep).rounded(.down))
            : boundedProductUnitCount(stock.rounded(.down))
    }

    func canIncrease(product: Product, currentQuantity: Int) -> Bool {
        if let commitmentLimit = seasonalCommitmentUnitLimitsByProductId[product.id],
           currentQuantity >= commitmentLimit {
            return false
        }
        if let maximumSelectionCount = product.maximumSelectionCount,
           currentQuantity >= maximumSelectionCount {
            return false
        }
        guard let finiteLimit = finiteStockLimit(for: product) else { return true }
        return currentQuantity < finiteLimit
    }

    func quantity(for product: Product) -> Int { selectedQuantities[product.id, default: 0] }

    func selectedEcoBasketOption(for product: Product) -> String {
        selectedEcoBasketOptions[product.id] ?? ecoBasketOptionPickup
    }

    func sanitizeSelectedStateForCurrentProducts() {
        guard !context.isLoading else { return }
        guard !products.isEmpty || selectedQuantities.isEmpty else { return }
        let productsById = Dictionary(uniqueKeysWithValues: products.map { ($0.id, $0) })
        let sanitizedQuantities = sanitizedSelectedQuantities(productsById: productsById)
        let sanitizedOptions = sanitizedEcoBasketOptions(
            sanitizedQuantities: sanitizedQuantities,
            productsById: productsById
        )
        let didChange = sanitizedQuantities != selectedQuantities || sanitizedOptions != selectedEcoBasketOptions
        selectedQuantities = sanitizedQuantities
        selectedEcoBasketOptions = sanitizedOptions
        if selectedQuantities.isEmpty {
            isCartVisible = false
        }
        if didChange {
            persistCurrentCartSnapshotSoon()
        }
    }

    func sanitizedSelectedQuantities(productsById: [String: Product]) -> [String: Int] {
        selectedQuantities.reduce(into: [String: Int]()) { partialResult, entry in
            guard let product = productsById[entry.key] else { return }
            guard entry.value > 0 else { return }
            let normalizedQuantity = max(entry.value, product.minimumSelectionCount)
            let weightLimitedQuantity = min(
                normalizedQuantity,
                product.maximumSelectionCount ?? normalizedQuantity
            )
            let stockLimitedQuantity: Int
            if let finiteLimit = finiteStockLimit(for: product) {
                stockLimitedQuantity = min(weightLimitedQuantity, finiteLimit)
            } else {
                stockLimitedQuantity = weightLimitedQuantity
            }
            let allowedQuantity = min(
                stockLimitedQuantity,
                seasonalCommitmentUnitLimitsByProductId[entry.key] ?? stockLimitedQuantity
            )
            if allowedQuantity > 0 {
                partialResult[entry.key] = allowedQuantity
            }
        }
    }

    func sanitizedEcoBasketOptions(
        sanitizedQuantities: [String: Int],
        productsById: [String: Product]
    ) -> [String: String] {
        sanitizedQuantities.reduce(into: [String: String]()) { partialResult, entry in
            guard entry.value > 0 else { return }
            guard let product = productsById[entry.key], product.isEcoBasket else { return }
            let option = selectedEcoBasketOptions[entry.key]
            if option == ecoBasketOptionPickup || option == ecoBasketOptionNoPickup {
                partialResult[entry.key] = option
            } else {
                partialResult[entry.key] = ecoBasketOptionPickup
            }
        }
    }

    func checkoutAlertForValidation(_ validation: MyOrderCheckoutValidationResult) -> MyOrderCheckoutAlert? {
        if validation.hasEcoBasketPriceMismatch {
            return .ecoBasketPriceMismatch
        }
        if !validation.incompatibleCommitmentProductNames.isEmpty {
            return .incompatibleCommitments(validation.incompatibleCommitmentProductNames)
        }
        if !validation.missingCommitmentProductNames.isEmpty {
            return .missingCommitments(validation.missingCommitmentProductNames)
        }
        if !validation.exceededCommitmentProductNames.isEmpty {
            return .exceededCommitments(validation.exceededCommitmentProductNames)
        }
        return nil
    }
}
