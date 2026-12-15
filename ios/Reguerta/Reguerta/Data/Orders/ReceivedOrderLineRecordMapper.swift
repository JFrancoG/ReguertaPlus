import CoreFoundation
import Foundation

/// Maps a Firestore-compatible order-line payload into the immutable value consumed by Orders.
///
/// Legacy numeric strings and fallback document identities remain supported. Boolean and non-finite scalars,
/// non-positive quantities, and negative prices or totals are rejected; invalid per-unit measures normalize to one so a
/// valid order line remains displayable without contaminating aggregate quantities.
func receivedOrderLineRecord(from data: [String: Any], fallbackDocumentID: String) -> ReceivedOrderLineRecord? {
    let orderId = receivedOrderString(from: data["orderId"]) ?? fallbackDocumentID
    let consumerId = receivedOrderString(from: data["userId"]) ?? "__consumer_unknown__"
    let consumerDisplayName = receivedOrderString(from: data["consumerDisplayName"]) ?? consumerId
    let productId = receivedOrderString(from: data["productId"]) ?? fallbackDocumentID
    let productName = receivedOrderString(from: data["productName"]) ?? "Producto"
    let companyName = receivedOrderString(from: data["companyName"]) ?? "Productor"
    let productImageUrl = receivedOrderString(from: data["productImageUrl"])
    guard let quantity = receivedOrderDouble(from: data["quantity"]), quantity > 0 else { return nil }
    let priceAtOrder = receivedOrderDouble(from: data["priceAtOrder"])
    guard data["priceAtOrder"] == nil || (priceAtOrder ?? -1) >= 0 else { return nil }
    let explicitSubtotal = receivedOrderDouble(from: data["subtotal"])
    guard data["subtotal"] == nil || explicitSubtotal != nil else { return nil }
    let subtotal = explicitSubtotal ?? quantity * (priceAtOrder ?? 0)
    guard subtotal.isFinite, subtotal >= 0 else { return nil }
    let container = receivedOrderContainer(from: data)
    let measureQuantityPerUnit = receivedOrderMeasureQuantityPerUnit(from: data)
    let measureUnitSingular = receivedOrderString(from: data["unitName"])
        ?? container.singular
    let measureUnitPlural = receivedOrderString(from: data["unitPlural"])
        ?? measureUnitSingular
    let measureUnitAbbreviation = receivedOrderString(from: data["unitAbbreviation"])
        ?? receivedOrderString(from: data["packContainerAbbreviation"])
    let pricingMode = receivedOrderString(from: data["pricingModeAtOrder"])?.lowercased()

    return ReceivedOrderLineRecord(
        id: "\(orderId)_\(productId)_\(consumerId)",
        orderId: orderId,
        consumerId: consumerId,
        consumerDisplayName: consumerDisplayName,
        productId: productId,
        productName: productName,
        productImageUrl: productImageUrl,
        companyName: companyName,
        packagingLine: receivedOrderPackagingLine(from: data, container: container),
        quantity: quantity,
        quantityUnitSingular: container.singular,
        quantityUnitPlural: container.plural,
        containerQuantity: container.quantity,
        measureQuantityPerUnit: measureQuantityPerUnit,
        measureUnitSingular: measureUnitSingular,
        measureUnitPlural: measureUnitPlural,
        measureUnitAbbreviation: measureUnitAbbreviation,
        isWeightPricing: pricingMode == ProductPricingMode.weight.rawValue,
        isBulkContainer: container.option == .bulk,
        subtotal: subtotal,
        skipsEcoBasketPickup: orderLineSkipsEcoBasketPickup(from: data)
    )
}

private struct ReceivedOrderContainer {
    let name: String?
    let singular: String
    let plural: String
    let quantity: Double
    let option: ProductContainerOption?
}

private func receivedOrderContainer(from data: [String: Any]) -> ReceivedOrderContainer {
    let containerName = receivedOrderString(from: data["packContainerName"])
    let containerOption = containerName.flatMap(ProductContainerOption.matching(name:))
    let quantityUnitSingular = containerName ?? receivedOrderString(from: data["unitName"]) ?? "ud."
    let quantityUnitPlural = receivedOrderString(from: data["packContainerPlural"])
        ?? containerOption?.plural
        ?? containerName
        ?? receivedOrderString(from: data["unitPlural"])
        ?? quantityUnitSingular
    let savedContainerQuantity = receivedOrderDouble(from: data["packContainerQty"]) ?? 1
    let containerQuantity = savedContainerQuantity > 0 ? savedContainerQuantity : 1
    return ReceivedOrderContainer(
        name: containerName,
        singular: quantityUnitSingular,
        plural: quantityUnitPlural,
        quantity: containerQuantity,
        option: containerOption
    )
}

private func receivedOrderPackagingLine(from data: [String: Any], container: ReceivedOrderContainer) -> String {
    let unitName = receivedOrderString(from: data["unitName"]) ?? ""
    let savedMeasure = receivedOrderDouble(from: data["unitQty"])
    let containerLabel: String
    if container.name != nil, container.quantity > 1, let savedMeasure, savedMeasure > 0 {
        containerLabel = "\(container.quantity.myOrderUiDecimal) \(container.plural)"
    } else {
        containerLabel = container.name ?? unitName
    }
    let quantity = receivedOrderMeasureQuantityPerUnit(from: data)
    let unitPlural = receivedOrderString(from: data["unitPlural"]) ?? unitName
    let unit = receivedOrdersIsApproximatelyOne(quantity) ? unitName : unitPlural
    return [containerLabel, quantity.myOrderUiDecimal, unit]
        .filter(\.isNotEmpty)
        .joined(separator: " ")
}

private func receivedOrderMeasureQuantityPerUnit(from data: [String: Any]) -> Double {
    let quantity = receivedOrderDouble(from: data["unitQty"])
        ?? receivedOrderDouble(from: data["packContainerQty"])
        ?? 1
    return quantity > 0 ? quantity : 1
}

private func receivedOrderString(from value: Any?) -> String? {
    guard let raw = value as? String else { return nil }
    let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
    return trimmed.isEmpty ? nil : trimmed
}

private func receivedOrderDouble(from value: Any?) -> Double? {
    if let number = value as? NSNumber {
        guard CFGetTypeID(number) != CFBooleanGetTypeID() else { return nil }
        let parsed = number.doubleValue
        return parsed.isFinite ? parsed : nil
    }
    if let raw = value as? String {
        guard let parsed = Double(raw.replacingOccurrences(of: ",", with: ".")), parsed.isFinite else { return nil }
        return parsed
    }
    return nil
}
