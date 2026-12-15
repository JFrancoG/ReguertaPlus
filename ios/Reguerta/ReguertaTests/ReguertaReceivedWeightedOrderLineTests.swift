import Foundation
import Testing

@testable import Reguerta

@MainActor @Test func receivedOrdersProductRowsDisplayOrderedUnitsForWeightedLines() {
    let line = receivedWeightedOrderLine(
        quantity: 200,
        subtotal: 4,
        priceAtOrder: 0.02,
        documentId: "order_weight_almond"
    )

    #expect(line?.orderedQuantity == 2)
    #expect(line?.totalMeasureQuantity == 200)
    #expect(line?.packagingLine == "A granel 100 gramos aprox.")

    let unitsStoredLine = receivedWeightedOrderLine(
        quantity: 2,
        subtotal: 4,
        priceAtOrder: 0.02,
        documentId: "order_weight_units_almond"
    )

    #expect(unitsStoredLine?.orderedQuantity == 2)
    #expect(unitsStoredLine?.totalMeasureQuantity == 200)

    let packPricedLine = receivedWeightedOrderLine(
        productId: "pistachio",
        productName: "Pistacho tostado y salado",
        quantity: 2,
        subtotal: 5.93,
        priceAtOrder: 2.965,
        unitName: "gramos",
        unitAbbreviation: "g",
        documentId: "order_weight_pack_price_pistachio"
    )

    #expect(packPricedLine?.orderedQuantity == 2)
    #expect(packPricedLine?.totalMeasureQuantity == 200)
}

@MainActor @Test func receivedOrdersKeepPackagesSeparateFromCanonicalKilograms() throws {
    let snapshot = try mixedCarrotOrderSnapshot()

    #expect(snapshot.byProductRows.count == 5)
    let bulkRow = try #require(snapshot.byProductRows.first { $0.bulkQuantityKg != nil })
    let boxedRow = try #require(snapshot.byProductRows.first { $0.quantityUnitLabel() == "cajas" })
    let pieceRow = try #require(snapshot.byProductRows.first { $0.quantityUnitLabel() == "piezas" })
    let kilograms = try #require(bulkRow.bulkQuantityKg)
    #expect(kilograms.myOrderUiDecimal(locale: Locale(identifier: "es_ES")) == "0,3")
    #expect(kilograms.myOrderUiDecimal(locale: Locale(identifier: "en_US")) == "0.3")
    #expect(bulkRow.packagingLine == "A granel")
    #expect(boxedRow.totalQuantity == 2)
    #expect(boxedRow.quantityUnitLabel() == "cajas")
    #expect(pieceRow.totalQuantity == 3)
    let bigBoxRow = try #require(snapshot.byProductRows.first { $0.quantityUnitLabel() == "Caja" })
    #expect(bigBoxRow.totalQuantity == 1)
    let bundleRow = try #require(snapshot.byProductRows.first { $0.packagingLine.lowercased().hasPrefix("2 cajas ") })
    #expect(bundleRow.totalQuantity == 1)
    #expect(Set(snapshot.byProductRows.map(\.id)).count == 5)
}

@MainActor @Test func receivedOrderQuantityPresentationPreservesPaidTotals() throws {
    let snapshot = try mixedCarrotOrderSnapshot()
    let memberLines = try #require(snapshot.byMemberGroups.first?.lines)
    #expect(memberLines.first { $0.id == "carrots_bulk_1|carrots" }?.bulkQuantityKg == 0.1)
    #expect(memberLines.first { $0.id == "carrots_bulk_1|carrots" }?.packagingLine == "A granel")
    #expect(memberLines.first { $0.id == "carrots_bulk_2|carrots" }?.bulkQuantityKg == 0.2)
    #expect(memberLines.first { $0.id == "carrots_box|carrots" }?.quantityUnitLabel() == "cajas")
    #expect(snapshot.byProductRows.map(\.subtotal).reduce(0, +) == 26)
    #expect(snapshot.byMemberGroups.first?.total == 26)
    #expect(snapshot.generalTotal == 26)
}

@MainActor @Test func receivedOrdersKeepEqualLabelsWithDifferentContainerCountsSeparate() throws {
    let singleBox = try receivedBulkOrderLine("carrots_single", [
        "packContainerName": "Caja",
        "packContainerQty": 1,
        "unitQty": 1
    ])
    let partialBox = try receivedBulkOrderLine("carrots_partial", [
        "packContainerName": "Caja",
        "packContainerQty": 0.5,
        "unitQty": 1
    ])
    let lines = [singleBox, partialBox]
    let snapshot = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: [:], purpose: .preparation)
    #expect(singleBox.packagingLine == partialBox.packagingLine)
    #expect(snapshot.byProductRows.map(\.containerQuantity) == [0.5, 1])
    #expect(Set(snapshot.byProductRows.map(\.id)).count == 2)
}

@MainActor @Test func receivedOrdersConvertLegacyGramWeightsAndKeepOtherQuantities() throws {
    let countedGrams = try #require(receivedWeightedOrderLine(
        quantity: 2,
        subtotal: 4,
        priceAtOrder: 0.02,
        unitName: "gr aprox.",
        unitAbbreviation: "gr",
        documentId: "almond_legacy"
    ))
    let measuredGrams = try #require(receivedWeightedOrderLine(
        quantity: 200, subtotal: 4, priceAtOrder: 0.02, documentId: "almond_measured"
    ))
    let unrecognizedUnit = try receivedBulkOrderLine("unknown_unit", ["unitAbbreviation": "L", "unitName": "litro"])
    let packagedWeight = try receivedBulkOrderLine("nonbulk_weight", ["packContainerName": "caja"])

    #expect(countedGrams.bulkQuantityKg == 0.2)
    #expect(measuredGrams.bulkQuantityKg == 0.2)
    #expect(unrecognizedUnit.bulkQuantityKg == nil)
    #expect(packagedWeight.bulkQuantityKg == nil)

    let lines = [countedGrams, measuredGrams]
    let snapshot = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: [:], purpose: .preparation)
    #expect(snapshot.byProductRows.first?.bulkQuantityKg == 0.4)
    #expect(snapshot.byProductRows.first?.packagingLine == "A granel")
    #expect(snapshot.byMemberGroups.first?.lines.compactMap(\.bulkQuantityKg) == [0.2, 0.2])
    #expect(snapshot.generalTotal == 8)
}

private func mixedCarrotOrderSnapshot() throws -> ReceivedOrdersSnapshot {
    let firstBulk = try receivedBulkOrderLine("carrots_bulk_1", ["quantity": 0.1, "subtotal": 1])
    let secondBulk = try receivedBulkOrderLine("carrots_bulk_2", ["quantity": 0.2, "subtotal": 2])
    let packaged = try receivedBulkOrderLine("carrots_box", [
        "quantity": 2,
        "unitQty": 1,
        "packContainerName": "caja",
        "packContainerPlural": "cajas",
        "pricingModeAtOrder": "fixed",
        "subtotal": 4
    ])
    let pieces = try receivedBulkOrderLine("carrots_piece", [
        "quantity": 3,
        "unitQty": 1,
        "packContainerName": "pieza",
        "packContainerPlural": "piezas",
        "pricingModeAtOrder": "fixed",
        "subtotal": 5
    ])
    let largeBox = try receivedBulkOrderLine("carrots_large_box", [
        "quantity": 1,
        "unitQty": 2,
        "packContainerName": "Caja",
        "pricingModeAtOrder": "fixed",
        "subtotal": 7
    ])
    let boxBundle = try receivedBulkOrderLine("carrots_bundle", [
        "quantity": 1,
        "unitQty": 1,
        "packContainerName": "caja",
        "packContainerQty": 2,
        "pricingModeAtOrder": "fixed",
        "subtotal": 7
    ])
    let lines = [firstBulk, secondBulk, packaged, pieces, largeBox, boxBundle]
    return buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: [:], purpose: .preparation)
}

private func receivedBulkOrderLine(_ orderId: String, _ overrides: [String: Any]) throws -> ReceivedOrderLineRecord {
    let base: [String: Any] = [
        "orderId": orderId,
        "userId": "member_1",
        "productId": "carrots",
        "productName": "Zanahorias",
        "quantity": 0.75,
        "subtotal": 2.25,
        "pricingModeAtOrder": "weight",
        "packContainerName": "A granel",
        "unitQty": 0.25,
        "unitName": "kilo",
        "unitAbbreviation": "kg"
    ]
    let payload = base.merging(overrides) { _, override in override }
    return try #require(receivedOrderLineRecord(from: payload, fallbackDocumentID: orderId))
}

private func receivedWeightedOrderLine(
    productId: String = "almond",
    productName: String = "Almendra",
    quantity: Double,
    subtotal: Double,
    priceAtOrder: Double,
    unitName: String = "gramos aprox.",
    unitAbbreviation: String = "g aprox.",
    documentId: String
) -> ReceivedOrderLineRecord? {
    receivedOrderLineRecord(
        from: [
            "orderId": documentId,
            "userId": "member_1",
            "consumerDisplayName": "Carmen",
            "productId": productId,
            "productName": productName,
            "quantity": quantity,
            "subtotal": subtotal,
            "priceAtOrder": priceAtOrder,
            "pricingModeAtOrder": "weight",
            "packContainerName": "A granel",
            "packContainerQty": 1,
            "unitQty": 100,
            "unitName": unitName,
            "unitAbbreviation": unitAbbreviation
        ],
        fallbackDocumentID: documentId
    )
}
