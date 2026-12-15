import Foundation

enum ProducerOrderStatus: String, CaseIterable, Equatable, Sendable {
    case unread
    case read
    case prepared
    case delivered

    static func from(_ rawValue: String?) -> ProducerOrderStatus {
        guard let rawValue else { return .unread }
        return ProducerOrderStatus(
            rawValue: rawValue.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        ) ?? .unread
    }

    var title: String {
        switch self {
        case .unread: return "Pendiente"
        case .read: return "Pendiente"
        case .prepared: return "Preparado"
        case .delivered: return "Entregado"
        }
    }
}

struct ReceivedOrderLineRecord: Identifiable, Equatable {
    let id: String
    let orderId: String
    let consumerId: String
    let consumerDisplayName: String
    let productId: String
    let productName: String
    let productImageUrl: String?
    let companyName: String
    let packagingLine: String
    let quantity: Double
    let quantityUnitSingular: String
    let quantityUnitPlural: String
    let containerQuantity: Double
    let measureQuantityPerUnit: Double
    let measureUnitSingular: String
    let measureUnitPlural: String
    let measureUnitAbbreviation: String?
    let isWeightPricing: Bool
    let isBulkContainer: Bool
    let subtotal: Double
    let skipsEcoBasketPickup: Bool

    var dedupKey: String {
        "\(orderId)|\(consumerId)|\(productId)"
    }

    var totalMeasureQuantity: Double {
        guard isWeightPricing else {
            return quantity * measureQuantityPerUnit
        }
        return weightQuantityRepresentsMeasure ? quantity : quantity * measureQuantityPerUnit
    }

    var orderedQuantity: Double {
        guard isWeightPricing, measureQuantityPerUnit > 0 else { return quantity }
        return weightQuantityRepresentsMeasure ? quantity / measureQuantityPerUnit : quantity
    }

    var bulkQuantityKg: Double? {
        guard isWeightPricing, isBulkContainer,
              let unit = [measureUnitAbbreviation, measureUnitSingular, measureUnitPlural]
                .lazy.compactMap(ReceivedOrderMassUnit.init).first else { return nil }
        let kilograms = unit == .kilogram ? quantity : totalMeasureQuantity / 1_000
        return kilograms.isFinite && kilograms > 0 ? kilograms : nil
    }

    private var weightQuantityRepresentsMeasure: Bool {
        guard isWeightPricing, measureQuantityPerUnit > 0 else { return true }
        return quantity >= measureQuantityPerUnit
    }
}

private enum ReceivedOrderMassUnit {
    case gram
    case kilogram

    init?(_ label: String?) {
        guard let token = label?.split(whereSeparator: \.isWhitespace).first else { return nil }
        switch token.lowercased().trimmingCharacters(in: CharacterSet(charactersIn: ".")) {
        case "g", "gr", "gramo", "gramos", "gram", "grams": self = .gram
        case "kg", "kilo", "kilos", "kilogramo", "kilogramos", "kilogram", "kilograms": self = .kilogram
        default: return nil
        }
    }
}

struct ReceivedOrdersProductRow: Identifiable, Equatable {
    struct Identity: Hashable {
        let productId: String
        let packaging: Packaging
    }

    enum Packaging: Hashable {
        case bulkWeight
        case packaged(unit: String, description: String, containers: Double, measurePerContainer: Double)
    }

    let productId: String
    let productName: String
    let productImageUrl: String?
    let companyName: String
    let packagingLine: String
    let totalQuantity: Double
    let quantityUnitSingular: String
    let quantityUnitPlural: String
    let subtotal: Double
    var containerQuantity = 1.0
    var measureQuantityPerUnit = 1.0
    var bulkQuantityKg: Double?

    var id: Identity {
        Identity(
            productId: productId,
            isBulkWeight: bulkQuantityKg != nil,
            quantityUnit: quantityUnitSingular,
            packagingLine: packagingLine,
            containerQuantity: containerQuantity,
            measureQuantityPerUnit: measureQuantityPerUnit
        )
    }

    func quantityUnitLabel() -> String {
        receivedOrdersIsApproximatelyOne(totalQuantity) ? quantityUnitSingular : quantityUnitPlural
    }
}

extension ReceivedOrdersProductRow.Identity {
    init(
        productId: String,
        isBulkWeight: Bool,
        quantityUnit: String,
        packagingLine: String,
        containerQuantity: Double,
        measureQuantityPerUnit: Double
    ) {
        self.productId = productId
        packaging = isBulkWeight ? .bulkWeight : .packaged(
            unit: quantityUnit.lowercased(),
            description: packagingLine.lowercased(),
            containers: containerQuantity,
            measurePerContainer: measureQuantityPerUnit
        )
    }
}

struct ReceivedOrdersMemberLine: Identifiable, Equatable {
    let id: String
    let productName: String
    let packagingLine: String
    let quantity: Double
    let quantityUnitSingular: String
    let quantityUnitPlural: String
    let subtotal: Double
    var bulkQuantityKg: Double?
    var skipsEcoBasketPickup = false

    func quantityUnitLabel() -> String {
        receivedOrdersIsApproximatelyOne(quantity) ? quantityUnitSingular : quantityUnitPlural
    }
}

struct ReceivedOrdersMemberGroup: Identifiable, Equatable {
    let id: String
    let orderId: String
    let consumerDisplayName: String
    let producerStatus: ProducerOrderStatus
    let lines: [ReceivedOrdersMemberLine]
    let total: Double
}

struct ReceivedOrdersSnapshot: Equatable {
    let byProductRows: [ReceivedOrdersProductRow]
    let byMemberGroups: [ReceivedOrdersMemberGroup]
    let generalTotal: Double
}

func receivedOrdersIsApproximatelyOne(_ value: Double) -> Bool { abs(value - 1) < 0.000_1 }

extension ReceivedOrdersSnapshot {
    func withProducerStatus(orderId: String, status: ProducerOrderStatus) -> ReceivedOrdersSnapshot {
        ReceivedOrdersSnapshot(
            byProductRows: byProductRows,
            byMemberGroups: byMemberGroups.map { group in
                if group.orderId == orderId {
                    return ReceivedOrdersMemberGroup(
                        id: group.id,
                        orderId: group.orderId,
                        consumerDisplayName: group.consumerDisplayName,
                        producerStatus: status,
                        lines: group.lines,
                        total: group.total
                    )
                }
                return group
            },
            generalTotal: generalTotal
        )
    }
}
