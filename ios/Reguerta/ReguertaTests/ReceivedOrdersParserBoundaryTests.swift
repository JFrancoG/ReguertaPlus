import Foundation
import Testing

@testable import Reguerta

@Suite("Received Orders parser boundary")
struct ReceivedOrdersParserBoundaryTests {
    @Test func parserIsOwnedByDataAndAbsentFromPresentation() throws {
        let declaration = "func receivedOrderLineRecord("
        let dataSource = try combinedSwiftSource(in: productionSourceRoot.appending(path: "Data/Orders"))
        let presentationDirectory = productionSourceRoot.appending(path: "Presentation/Orders")
        let presentationSource = try combinedSwiftSource(in: presentationDirectory)

        #expect(dataSource.occurrenceCount(of: declaration) == 1)
        #expect(presentationSource.occurrenceCount(of: declaration) == 0)
    }

    @Test func deliveryIsScopedAcrossProducerAndConsumerReads() {
        let order: [String: Any] = [
            "producerStatus": "prepared",
            "producerStatusUpdatedBy": "vendor_one",
            "producerStatusesByVendor": ["vendor_one": "delivered", "vendor_three": "read"]
        ]
        let consumer = myOrderProducerStatusSnapshot(from: order)

        #expect(receivedOrderStatus(from: order, producerId: "vendor_one") == .delivered)
        #expect(receivedOrderStatus(from: order, producerId: "vendor_two") == .unread)
        #expect(receivedOrderStatus(from: order, producerId: "vendor_three") == .read)
        #expect(consumer.byVendor == ["vendor_one": .delivered, "vendor_three": .read])
        #expect(consumer.legacyStatus == .unread)
    }

    @Test func scopedDeliveryPreservesLegacyPreparationForOtherVendors() {
        let order: [String: Any] = [
            "producerStatus": "prepared",
            "producerStatusUpdatedBy": "administrator",
            "producerStatusDeliveryUpdatedBy": "vendor_one",
            "producerStatusesByVendor": ["vendor_one": "delivered"]
        ]
        let consumer = myOrderProducerStatusSnapshot(from: order)

        #expect(receivedOrderStatus(from: order, producerId: "vendor_one") == .delivered)
        #expect(receivedOrderStatus(from: order, producerId: "vendor_two") == .prepared)
        #expect(consumer.byVendor == ["vendor_one": .delivered])
        #expect(consumer.legacyStatus == .prepared)
    }

    @Test func producerWhoWroteTheLegacyGlobalStatusCanDeliverTheirOwnShare() {
        let order: [String: Any] = [
            "producerStatus": "prepared",
            "producerStatusUpdatedBy": "vendor_one",
            "producerStatusDeliveryUpdatedBy": "vendor_one",
            "producerStatusLegacyGlobalActor": "vendor_one",
            "producerStatusesByVendor": ["vendor_one": "delivered", "vendor_three": "read"]
        ]
        let consumer = myOrderProducerStatusSnapshot(from: order)

        #expect(receivedOrderStatus(from: order, producerId: "vendor_one") == .delivered)
        #expect(receivedOrderStatus(from: order, producerId: "vendor_two") == .prepared)
        #expect(receivedOrderStatus(from: order, producerId: "vendor_three") == .read)
        #expect(consumer.byVendor == ["vendor_one": .delivered, "vendor_three": .read])
        #expect(consumer.legacyStatus == .prepared)
    }

    @Test func consumerKeepsUnreadForMalformedExplicitScopedStatus() {
        let order: [String: Any] = [
            "producerStatus": "prepared",
            "producerStatusesByVendor": ["vendor_one": NSNull()]
        ]
        let consumer = myOrderProducerStatusSnapshot(from: order)

        #expect(consumer.byVendor == ["vendor_one": .unread])
        #expect(consumer.legacyStatus == .prepared)
    }

    @Test func genuinelyLegacyProducerStatusRemainsReadable() {
        let order: [String: Any] = [
            "producerStatus": "delivered",
            "producerStatusUpdatedBy": "administrator",
            "producerStatusesByVendor": ["vendor_one": "prepared"]
        ]
        let consumer = myOrderProducerStatusSnapshot(from: order)

        #expect(receivedOrderStatus(from: order, producerId: "vendor_one") == .prepared)
        #expect(receivedOrderStatus(from: order, producerId: "vendor_two") == .delivered)
        #expect(consumer.byVendor == ["vendor_one": .prepared])
        #expect(consumer.legacyStatus == .delivered)
    }

    @Test func parserPreservesFirestoreNormalizationAndFallbacks() throws {
        let record = try #require(receivedOrderLineRecord(
            from: [
                "orderId": " order_1 ",
                "userId": " member_1 ",
                "consumerDisplayName": "  ",
                "productId": "",
                "productName": " ",
                "productImageUrl": " https://example.com/product.png ",
                "quantity": "2,5",
                "priceAtOrder": NSNumber(value: 4),
                "packContainerName": "Caja",
                "unitQty": "2",
                "unitName": "kilo",
                "unitPlural": "kilos",
                "unitAbbreviation": "kg",
                "pricingModeAtOrder": " WEIGHT "
            ],
            fallbackDocumentID: "fallback_doc"
        ))

        #expect(record.id == "order_1_fallback_doc_member_1")
        #expect(record.orderId == "order_1")
        #expect(record.consumerId == "member_1")
        #expect(record.consumerDisplayName == "member_1")
        #expect(record.productId == "fallback_doc")
        #expect(record.productName == "Producto")
        #expect(record.productImageUrl == "https://example.com/product.png")
        #expect(record.companyName == "Productor")
        #expect(record.packagingLine == "Caja 2 kilos")
        #expect(record.quantity == 2.5)
        #expect(record.quantityUnitSingular == "Caja")
        #expect(record.quantityUnitPlural == "Cajas")
        #expect(record.measureQuantityPerUnit == 2)
        #expect(record.measureUnitSingular == "kilo")
        #expect(record.measureUnitPlural == "kilos")
        #expect(record.measureUnitAbbreviation == "kg")
        #expect(record.isWeightPricing)
        #expect(record.subtotal == 10)
    }

    @Test func parserRejectsMissingAndNonPositiveQuantities() {
        let missingQuantity = receivedOrderLineRecord(from: [:], fallbackDocumentID: "missing")
        let zeroQuantity = receivedOrderLineRecord(from: ["quantity": 0], fallbackDocumentID: "zero")
        let negativeQuantity = receivedOrderLineRecord(from: ["quantity": -1], fallbackDocumentID: "negative")

        #expect(missingQuantity == nil)
        #expect(zeroQuantity == nil)
        #expect(negativeQuantity == nil)
    }

    @Test func parserRejectsBooleanNonFiniteAndNegativeMonetaryScalars() {
        let booleanQuantity = receivedOrderLineRecord(
            from: ["quantity": NSNumber(value: true)],
            fallbackDocumentID: "boolean"
        )
        let infiniteQuantity = receivedOrderLineRecord(
            from: ["quantity": Double.infinity],
            fallbackDocumentID: "infinite_quantity"
        )
        let infiniteSubtotal = receivedOrderLineRecord(
            from: ["quantity": 1, "subtotal": Double.infinity],
            fallbackDocumentID: "infinite_subtotal"
        )
        let booleanPrice = receivedOrderLineRecord(
            from: ["quantity": 1, "priceAtOrder": NSNumber(value: true)],
            fallbackDocumentID: "boolean_price"
        )
        let infinitePrice = receivedOrderLineRecord(
            from: ["quantity": 1, "priceAtOrder": Double.infinity],
            fallbackDocumentID: "infinite_price"
        )
        let negativeSubtotal = receivedOrderLineRecord(
            from: ["quantity": 1, "subtotal": -1],
            fallbackDocumentID: "negative_subtotal"
        )

        #expect(booleanQuantity == nil)
        #expect(infiniteQuantity == nil)
        #expect(infiniteSubtotal == nil)
        #expect(booleanPrice == nil)
        #expect(infinitePrice == nil)
        #expect(negativeSubtotal == nil)
    }

    @Test func parserRejectsNegativePriceEvenWhenExplicitSubtotalIsPositive() {
        let record = receivedOrderLineRecord(
            from: ["quantity": 1, "priceAtOrder": -1, "subtotal": 1],
            fallbackDocumentID: "negative_price"
        )

        #expect(record == nil)
    }

    @Test func parserNormalizesInvalidMeasureQuantityToOne() throws {
        let zeroMeasure = try #require(receivedOrderLineRecord(
            from: ["quantity": 1, "unitQty": 0],
            fallbackDocumentID: "zero_measure"
        ))
        let infiniteMeasure = try #require(receivedOrderLineRecord(
            from: ["quantity": 1, "unitQty": Double.infinity],
            fallbackDocumentID: "infinite_measure"
        ))

        #expect(zeroMeasure.measureQuantityPerUnit == 1)
        #expect(infiniteMeasure.measureQuantityPerUnit == 1)
    }

    @Test func preparationCountsOnlyPickupWithoutChangingPaidOrdersOrHistory() throws {
        let luis = try pickupLine(for: "luis", fields: ["ecoBasketOptionAtOrder": "pickup"])
        let marta = try pickupLine(for: "marta", fields: ["ecoBasketOptionAtOrder": "no_pickup"])
        let lines = [luis, marta]
        let statuses: [String: ProducerOrderStatus] = ["luis": .prepared, "marta": .read]
        let preparation = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: statuses, purpose: .preparation)
        let history = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: statuses, purpose: .history)

        #expect(preparation.byProductRows.map(\.totalQuantity) == [1])
        #expect(history.byProductRows.map(\.totalQuantity) == [2])
        #expect(preparation.generalTotal == 26)
        #expect(history.generalTotal == 26)

        let luisOrder = try #require(preparation.byMemberGroups.first { $0.orderId == "luis" })
        let martaOrder = try #require(preparation.byMemberGroups.first { $0.orderId == "marta" })
        #expect(luisOrder.total == 13 && luisOrder.producerStatus == .prepared)
        #expect(martaOrder.total == 13 && martaOrder.producerStatus == .read)
        #expect(luisOrder.lines.map(\.skipsEcoBasketPickup) == [false])
        #expect(martaOrder.lines.map(\.skipsEcoBasketPickup) == [true])
        let luisHistory = try #require(history.byMemberGroups.first { $0.orderId == "luis" })
        let martaHistory = try #require(history.byMemberGroups.first { $0.orderId == "marta" })
        #expect(luisHistory.lines.map(\.skipsEcoBasketPickup) == [false])
        #expect(martaHistory.lines.map(\.skipsEcoBasketPickup) == [true])
    }

    @Test func preparationKeepsPaidMemberOrderWhenOnlyLegacyNoPickupExists() throws {
        let marta = try pickupLine(for: "marta", fields: ["ecoBasketOption": "no_pickup"])
        let preparation = buildReceivedOrdersSnapshot(from: [marta], statusesByOrderId: [:], purpose: .preparation)

        #expect(preparation.byProductRows.isEmpty)
        #expect(preparation.generalTotal == 13)
        #expect(preparation.byMemberGroups.flatMap(\.lines).map(\.skipsEcoBasketPickup) == [true])
    }

    @Test func preparationTreatsMissingPickupAsNormalAndPrefersCurrentFieldEvenWhenNull() throws {
        let lines = [
            try pickupLine(for: "missing", fields: [:]),
            try pickupLine(for: "null", fields: ["ecoBasketOption": "no_pickup", "ecoBasketOptionAtOrder": NSNull()]),
            try pickupLine(for: "pickup", fields: ["ecoBasketOption": "no_pickup", "ecoBasketOptionAtOrder": "pickup"])
        ]
        let preparation = buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: [:], purpose: .preparation)

        #expect(preparation.byProductRows.map(\.totalQuantity) == [3])
        #expect(preparation.generalTotal == 39)
        #expect(preparation.byMemberGroups.flatMap(\.lines).map(\.skipsEcoBasketPickup) == [false, false, false])
    }

    private func pickupLine(for order: String, fields: [String: Any]) throws -> ReceivedOrderLineRecord {
        let base: [String: Any] = [
            "orderId": order,
            "userId": order,
            "productId": "eco_basket",
            "productName": "Ecocesta de Huerta Norte",
            "packContainerName": "Ecocesta",
            "packContainerPlural": "Ecocestas",
            "quantity": 1,
            "subtotal": 13
        ]
        let document = base.merging(fields) { _, value in value }
        return try #require(receivedOrderLineRecord(from: document, fallbackDocumentID: order))
    }

    private var productionSourceRoot: URL {
        URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent()
            .deletingLastPathComponent()
            .appending(path: "Reguerta")
    }

    private func combinedSwiftSource(in directory: URL) throws -> String {
        try FileManager.default.contentsOfDirectory(at: directory, includingPropertiesForKeys: nil)
            .filter { $0.pathExtension == "swift" }
            .sorted { $0.path < $1.path }
            .map { try String(contentsOf: $0, encoding: .utf8) }
            .joined(separator: "\n")
    }
}

private extension String {
    func occurrenceCount(of value: String) -> Int {
        components(separatedBy: value).count - 1
    }
}
