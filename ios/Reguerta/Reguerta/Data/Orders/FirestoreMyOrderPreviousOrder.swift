import FirebaseFirestore
import Foundation

extension FirestoreOrdersRepository {
    func loadMyOrderProducerStatuses(
        currentMember: Member?,
        weekKey: String,
        environment: ReguertaFirestoreEnvironment
    ) async -> MyOrderProducerStatusSnapshot {
        guard let member = currentMember else {
            return MyOrderProducerStatusSnapshot(byVendor: [:], legacyStatus: .unread)
        }
        let firestorePath = ReguertaFirestorePath(environment: environment)
        do {
            let orderDocuments = try await fetchMyOrderOwnedWeekDocuments(
                collectionPath: firestorePath.collectionPath(.orders),
                memberId: member.id,
                weekKey: weekKey
            )
            guard orderDocuments.count == 1, let payload = orderDocuments.values.first else {
                return MyOrderProducerStatusSnapshot(byVendor: [:], legacyStatus: .unread)
            }
            return myOrderProducerStatusSnapshot(from: payload)
        } catch {
            return MyOrderProducerStatusSnapshot(byVendor: [:], legacyStatus: .unread)
        }
    }

    func fetchPreviousWeekOrderSnapshot(
        currentMember: Member?,
        previousWeekKey: String,
        environment: ReguertaFirestoreEnvironment
    ) async throws -> MyOrderPreviousOrderSnapshot? {
        try await fetchOrderSummarySnapshot(
            currentMember: currentMember,
            weekKey: previousWeekKey,
            environment: environment
        )
    }

    func fetchOrderSummarySnapshot(
        currentMember: Member?,
        weekKey: String,
        environment: ReguertaFirestoreEnvironment
    ) async throws -> MyOrderPreviousOrderSnapshot? {
        guard let member = currentMember else { return nil }
        let firestorePath = ReguertaFirestorePath(environment: environment)
        let readTargets = resolvePreviousOrderReadTargets(
            firestorePath: firestorePath
        )
        let deterministicOrderId = "\(member.id)_\(weekKey)"
        var lastError: Error?
        var hasSuccessfulRead = false

        for target in readTargets {
            do {
                let snapshot = try await fetchPreviousWeekOrderSnapshot(
                    target: target,
                    deterministicOrderId: deterministicOrderId,
                    memberId: member.id,
                    previousWeekKey: weekKey
                )
                hasSuccessfulRead = true
                if let snapshot {
                    return snapshot
                }
            } catch {
                lastError = error
                continue
            }
        }

        if !hasSuccessfulRead, let lastError {
            throw lastError
        }
        return nil
    }
}

func resolvePreviousOrderReadTargets(firestorePath: ReguertaFirestorePath) -> [MyOrderCheckoutWriteTarget] {
    [
        (
            orders: firestorePath.collectionPath(.orders),
            orderlines: firestorePath.collectionPath(.orderlines)
        )
    ]
}

extension FirestoreOrdersRepository {
    func fetchPreviousWeekOrderSnapshot(
        target: MyOrderCheckoutWriteTarget,
        deterministicOrderId: String,
        memberId: String,
        previousWeekKey: String
    ) async throws -> MyOrderPreviousOrderSnapshot? {
        let orderDocuments = try await fetchPreviousOrderDocuments(
            target: target,
            memberId: memberId,
            weekKey: previousWeekKey
        )

        let candidateOrderIds = myOrderCandidateOrderIds(
            deterministicOrderId: deterministicOrderId,
            discoveredOrderIds: Array(orderDocuments.keys)
        )
        let lineDocuments = try await fetchPreviousOrderLineDocuments(
            target: target,
            candidateOrderIds: candidateOrderIds,
            memberId: memberId,
            weekKey: previousWeekKey
        )

        let lines = lineDocuments.values.map { data in
            myOrderPreviousLine(from: data)
        }
        let groups = buildMyOrderPreviousGroups(from: lines)
        guard !groups.isEmpty else { return nil }

        let documentedTotals = orderDocuments.values.compactMap { data in
            (data["total"] as? NSNumber)?.doubleValue
        }
        let total = documentedTotals.isEmpty
            ? groups.reduce(0) { $0 + $1.subtotal }
            : documentedTotals.reduce(0, +)

        return MyOrderPreviousOrderSnapshot(
            weekKey: previousWeekKey,
            groups: groups,
            total: total
        )
    }

    private func fetchPreviousOrderDocuments(
        target: MyOrderCheckoutWriteTarget,
        memberId: String,
        weekKey: String
    ) async throws -> [String: [String: Any]] {
        try await fetchMyOrderOwnedWeekDocuments(
            collectionPath: target.orders,
            memberId: memberId,
            weekKey: weekKey
        )
    }

    private func fetchPreviousOrderLineDocuments(
        target: MyOrderCheckoutWriteTarget,
        candidateOrderIds: [String],
        memberId: String,
        weekKey: String
    ) async throws -> [String: [String: Any]] {
        try await fetchMyOrderOwnedLineDocuments(
            collectionPath: target.orderlines,
            orderIds: candidateOrderIds,
            memberId: memberId,
            weekKey: weekKey
        )
    }
}

nonisolated func myOrderCandidateOrderIds(deterministicOrderId: String, discoveredOrderIds: [String]) -> [String] {
    normalizedUniqueMyOrderIds([deterministicOrderId] + discoveredOrderIds)
}

func buildMyOrderPreviousGroups(from lines: [MyOrderPreviousOrderLine]) -> [MyOrderPreviousOrderGroup] {
    let grouped = Dictionary(grouping: lines) { line in
        MyOrderPreviousGroupKey(
            vendorId: line.vendorId,
            companyName: line.companyName
        )
    }
    let groups = grouped.map { key, groupedLines -> MyOrderPreviousOrderGroup in
        let sortedLines = groupedLines.sorted {
            $0.productName.localizedCaseInsensitiveCompare($1.productName) == .orderedAscending
        }
        let subtotal = sortedLines.reduce(0.0) { partial, line in
            partial + line.subtotal
        }
        return MyOrderPreviousOrderGroup(
            vendorId: key.vendorId,
            companyName: key.companyName,
            lines: sortedLines,
            subtotal: subtotal
        )
    }
    return groups.sorted {
        $0.companyName.localizedCaseInsensitiveCompare($1.companyName) == .orderedAscending
    }
}

/// Uses the charged amount before the catalog price projected by legacy imports.
func myOrderSavedEcocestaPrice(from data: [String: Any]) -> Double? {
    let unitPrice: Double?
    if data["subtotal"] != nil {
        guard let subtotal = receivedOrderDouble(from: data["subtotal"]), subtotal > 0,
              let quantity = receivedOrderDouble(from: data["quantity"]), quantity > 0 else { return nil }
        unitPrice = subtotal / quantity
    } else {
        unitPrice = receivedOrderDouble(from: data["priceAtOrder"])
    }
    guard let unitPrice, unitPrice > 0, unitPrice.isFinite else { return nil }
    let scaled = unitPrice * 100
    let rounded = scaled.rounded()
    guard abs(scaled - rounded) < 0.000_1, let cents = Int(exactly: rounded),
          EcocestaPriceSchedule.validPriceCents.contains(cents) else { return nil }
    return Double(cents) / 100
}

func myOrderPreviousLine(from data: [String: Any]) -> MyOrderPreviousOrderLine {
    let vendorId = ((data["vendorId"] as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 } ?? "__vendor_unknown__"
    let companyName = ((data["companyName"] as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 } ?? vendorId
    let productName = ((data["productName"] as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 } ?? "Producto"
    let quantity = receivedOrderDouble(from: data["quantity"]) ?? 0
    let subtotal = receivedOrderDouble(from: data["subtotal"])
        ?? quantity * (receivedOrderDouble(from: data["priceAtOrder"]) ?? 0)
    let unitName = ((data["unitName"] as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 } ?? "ud."

    return MyOrderPreviousOrderLine(
        vendorId: vendorId,
        companyName: companyName,
        productName: productName,
        packagingLine: myOrderPackagingLine(from: data),
        quantityLabel: myOrderQuantityLabel(
            quantity: quantity,
            pricingMode: (data["pricingModeAtOrder"] as? String)?
                .trimmingCharacters(in: .whitespacesAndNewlines),
            unitName: unitName,
            unitAbbreviation: (data["unitAbbreviation"] as? String)?
                .trimmingCharacters(in: .whitespacesAndNewlines)
        ),
        subtotal: subtotal,
        productID: data["productId"] as? String,
        priceAtOrder: myOrderSavedEcocestaPrice(from: data),
        skipsEcoBasketPickup: orderLineSkipsEcoBasketPickup(from: data)
    )
}

func myOrderProducerStatusSnapshot(from data: [String: Any]) -> MyOrderProducerStatusSnapshot {
    let rawMap = data["producerStatusesByVendor"] as? [String: Any] ?? [:]
    let byVendor = rawMap.reduce(into: [String: ProducerOrderStatus]()) { partialResult, entry in
        let vendorId = entry.key.trimmingCharacters(in: .whitespacesAndNewlines)
        guard vendorId.isNotEmpty else { return }
        partialResult[vendorId] = ProducerOrderStatus.from(entry.value as? String)
    }
    return MyOrderProducerStatusSnapshot(
        byVendor: byVendor,
        legacyStatus: fallbackProducerOrderStatus(from: data, statusesByVendor: rawMap)
    )
}

func myOrderPackagingLine(from data: [String: Any], locale: Locale = reguertaPresentationLocale()) -> String {
    let containerName = ((data["packContainerName"] as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 }
    let containerQuantity = (data["packContainerQty"] as? NSNumber)?.doubleValue
    var containerComponents: [String] = []
    if let containerQuantity, abs(containerQuantity - 1) >= 0.000_1 {
        containerComponents.append(containerQuantity.myOrderUiDecimal(locale: locale))
    }
    if let containerName {
        containerComponents.append(containerName)
    }

    let measureQuantity = (data["unitQty"] as? NSNumber)?.doubleValue ?? 1
    let unitName = ((data["unitName"] as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 } ?? ""
    let unitPlural = ((data["unitPlural"] as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 } ?? unitName
    let unit =
        ((data["unitAbbreviation"] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines))
        .flatMap { $0.isEmpty ? nil : $0 } ??
        (abs(measureQuantity - 1) < 0.000_1 ? unitName : unitPlural)

    return [
        containerComponents.joined(separator: " "),
        measureQuantity.myOrderUiDecimal(locale: locale),
        unit
    ]
        .filter { !$0.isEmpty }
        .joined(separator: " ")
}

func myOrderQuantityLabel(
    quantity: Double,
    pricingMode: String?,
    unitName: String,
    unitAbbreviation: String?
) -> String {
    if pricingMode?.lowercased() == "weight" {
        let unit = unitAbbreviation?.isEmpty == false ? unitAbbreviation! : unitName
        return "\(quantity.myOrderUiDecimal) \(unit)"
    }
    if quantity == 1 {
        return "1 ud."
    }
    return "\(quantity.myOrderUiDecimal) uds."
}
