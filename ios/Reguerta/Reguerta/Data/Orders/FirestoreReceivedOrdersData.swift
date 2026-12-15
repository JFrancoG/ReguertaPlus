import FirebaseFirestore
import Foundation
import Synchronization

enum ReceivedOrdersSnapshotPurpose {
    case preparation
    case history
}

extension FirestoreOrdersRepository {
    func fetchReceivedOrdersSnapshotForProducer(
        producerId: String,
        targetWeekKey: String,
        purpose: ReceivedOrdersSnapshotPurpose,
        environment: ReguertaFirestoreEnvironment
    ) async throws -> ReceivedOrdersSnapshot? {
        let firestorePath = ReguertaFirestorePath(environment: environment)
        let lines = try await fetchReceivedOrderLines(
            producerId: producerId,
            targetWeekKey: targetWeekKey,
            readTargets: receivedOrderlineReadTargets(firestorePath: firestorePath)
        )
        guard !lines.isEmpty else { return nil }
        let statusesByOrderId = try await fetchReceivedOrderStatusesByOrderId(
            orderIds: lines.map(\.orderId),
            producerId: producerId,
            environment: environment
        )
        let synchronizedStatuses: [String: ProducerOrderStatus]
        if purpose == .preparation {
            synchronizedStatuses = await synchronizeUnreadReceivedOrderStatuses(
                statusesByOrderId: statusesByOrderId,
                producerId: producerId,
                environment: environment
            )
        } else {
            synchronizedStatuses = statusesByOrderId
        }

        return buildReceivedOrdersSnapshot(from: lines, statusesByOrderId: synchronizedStatuses, purpose: purpose)
    }

    func fetchReceivedOrderHistoryWeekKeys(
        producerId: String,
        environment: ReguertaFirestoreEnvironment
    ) async throws -> [String] {
        let normalizedProducerId = producerId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard normalizedProducerId.isNotEmpty else { return [] }

        let firestorePath = ReguertaFirestorePath(environment: environment)
        var weekKeys = Set<String>()
        var hasSuccessfulRead = false
        var lastError: Error?

        for orderlinesPath in receivedOrderlineReadTargets(firestorePath: firestorePath) {
            do {
                let snapshot = try await storedDB.collection(orderlinesPath)
                    .whereField("vendorId", isEqualTo: normalizedProducerId)
                    .getDocuments()
                hasSuccessfulRead = true
                for document in snapshot.documents {
                    if let weekKey = document.data()["weekKey"] as? String,
                       weekKey.isValidIsoWeekKey {
                        weekKeys.insert(weekKey)
                    }
                }
            } catch {
                lastError = error
            }
        }

        if !hasSuccessfulRead, let lastError {
            throw lastError
        }

        return weekKeys.sorted()
    }

    func writeReceivedOrderProducerStatus(
        orderId: String,
        producerId: String,
        status: ProducerOrderStatus,
        environment: ReguertaFirestoreEnvironment,
        nowMillis: Int64
    ) async -> ReceivedOrderStatusWriteResult {
        let firestorePath = ReguertaFirestorePath(environment: environment)
        let writeTargets = [
            firestorePath.collectionPath(.orders)
        ]
        var lastFailure: ReceivedOrderStatusWriteResult = .failure

        for ordersPath in writeTargets {
            let documentPath = "\(ordersPath)/\(orderId)"
            do {
                if status == .delivered {
                    let saved = try await transactReceivedOrderStatus(
                        documentPath: documentPath,
                        producerId: producerId,
                        status: .delivered,
                        nowMillis: nowMillis
                    )
                    return saved == .delivered ? .success : .failure
                }
                let fields = receivedOrderStatusFields(producerId: producerId, status: status, nowMillis: nowMillis)
                try await storedDB.document(documentPath).updateData(fields)
                return .success
            } catch {
                lastFailure = receivedOrderStatusWriteResult(from: error)
            }
        }

        return lastFailure
    }
}

private func receivedOrderStatusFields(
    producerId: String,
    status: ProducerOrderStatus,
    nowMillis: Int64
) -> [String: Any] {
    var fields: [String: Any] = [
        "producerStatusesByVendor.\(producerId)": status.rawValue,
        "updatedAt": Timestamp(date: Date(timeIntervalSince1970: TimeInterval(nowMillis) / 1_000))
    ]
    if status == .delivered {
        // A delivery does not change the legacy status or the vendor it was attributed to.
        fields["producerStatusDeliveryUpdatedBy"] = producerId
    } else {
        fields["producerStatus"] = status.rawValue
        fields["producerStatusUpdatedBy"] = producerId
    }
    return fields
}

private func receivedOrderlineReadTargets(firestorePath: ReguertaFirestorePath) -> [String] {
    [
        firestorePath.collectionPath(.orderlines)
    ]
}

/// Reduces a status-write failure to the narrow feedback result exposed outside Data.
///
/// Only an authorization denial recognized by the shared Firestore mapper retains that meaning. Cancellation,
/// transient infrastructure failures, malformed data, and unrelated errors remain generic failures so numeric codes
/// from another domain cannot leak through the boundary.
func receivedOrderStatusWriteResult(from error: any Error) -> ReceivedOrderStatusWriteResult {
    let mappedError = FirestoreRepositoryErrorMapper.map(error, resource: "orders.write")
    guard let repositoryError = mappedError as? RepositoryError else { return .failure }

    return switch repositoryError {
    case .permissionDenied:
        .permissionDenied
    case .notFound, .unavailable, .invalidData, .unknown:
        .failure
    }
}

extension FirestoreOrdersRepository {
    private func fetchReceivedOrderLines(
        producerId: String,
        targetWeekKey: String,
        readTargets: [String]
    ) async throws -> [ReceivedOrderLineRecord] {
        var dedupedLinesByKey: [String: ReceivedOrderLineRecord] = [:]
        var hasSuccessfulRead = false
        var lastError: Error?

        for orderlinesPath in readTargets {
            do {
                let snapshot = try await storedDB.collection(orderlinesPath)
                    .whereField("vendorId", isEqualTo: producerId)
                    .whereField("weekKey", isEqualTo: targetWeekKey)
                    .getDocuments()
                hasSuccessfulRead = true
                for document in snapshot.documents {
                    if let line = receivedOrderLineRecord(
                        from: document.data(),
                        fallbackDocumentID: document.documentID
                    ) {
                        dedupedLinesByKey[line.dedupKey] = line
                    }
                }
            } catch {
                lastError = error
            }
        }

        if !hasSuccessfulRead, let lastError {
            throw lastError
        }

        return dedupedLinesByKey.values.sorted { lhs, rhs in
            if lhs.consumerDisplayName != rhs.consumerDisplayName {
                return lhs.consumerDisplayName.localizedCaseInsensitiveCompare(
                    rhs.consumerDisplayName
                ) == .orderedAscending
            }
            return lhs.productName.localizedCaseInsensitiveCompare(rhs.productName) == .orderedAscending
        }
    }

    private func fetchReceivedOrderStatusesByOrderId(
        orderIds: [String],
        producerId: String,
        environment: ReguertaFirestoreEnvironment
    ) async throws -> [String: ProducerOrderStatus] {
        let dedupedOrderIds = Array(Set(orderIds)).filter(\.isNotEmpty)
        guard !dedupedOrderIds.isEmpty else { return [:] }

        let firestorePath = ReguertaFirestorePath(environment: environment)
        let readTargets = [
            firestorePath.collectionPath(.orders)
        ]
        var statusesByOrderId: [String: ProducerOrderStatus] = [:]
        for ordersPath in readTargets {
            for orderId in dedupedOrderIds {
                let document = try await storedDB.document("\(ordersPath)/\(orderId)").getDocument()
                if document.exists {
                    statusesByOrderId[document.documentID] = receivedOrderStatus(
                        from: document.data() ?? [:],
                        producerId: producerId
                    )
                }
            }
        }
        return statusesByOrderId
    }

    private func synchronizeUnreadReceivedOrderStatuses(
        statusesByOrderId: [String: ProducerOrderStatus],
        producerId: String,
        environment: ReguertaFirestoreEnvironment
    ) async -> [String: ProducerOrderStatus] {
        let unreadOrderIds = statusesByOrderId
            .filter { $0.value == .unread }
            .map(\.key)
        guard !unreadOrderIds.isEmpty else { return statusesByOrderId }

        let ordersPath = ReguertaFirestorePath(environment: environment).collectionPath(.orders)
        var synchronizedStatuses = statusesByOrderId
        for orderId in unreadOrderIds {
            let status = try? await transactReceivedOrderStatus(
                documentPath: "\(ordersPath)/\(orderId)",
                producerId: producerId,
                status: .read,
                nowMillis: Int64(Date().timeIntervalSince1970 * 1_000)
            )
            if let status {
                synchronizedStatuses[orderId] = status
            }
        }
        return synchronizedStatuses
    }

    /// Automatic read preserves newer states. Delivery keeps the provenance of a shared legacy state.
    private func transactReceivedOrderStatus(
        documentPath: String,
        producerId: String,
        status: ProducerOrderStatus,
        nowMillis: Int64
    ) async throws -> ProducerOrderStatus? {
        try Task.checkCancellation()
        let document = Mutex(storedDB.document(documentPath))
        return try await withCheckedThrowingContinuation { continuation in
            storedDB.runTransaction({ transaction, errorPointer in
                document.withLock { document in
                    do {
                        let snapshot = try transaction.getDocument(document)
                        guard snapshot.exists, let data = snapshot.data() else { return nil }
                        let currentStatus = receivedOrderStatus(from: data, producerId: producerId)
                        if status == .read, currentStatus != .unread {
                            return currentStatus
                        }
                        var fields = receivedOrderStatusFields(
                            producerId: producerId,
                            status: status,
                            nowMillis: nowMillis
                        )
                        let statusesByVendor = data["producerStatusesByVendor"] as? [String: Any] ?? [:]
                        if status == .delivered, data["producerStatusUpdatedBy"] as? String == producerId,
                           !(statusesByVendor[producerId] is String) {
                            fields["producerStatusLegacyGlobalActor"] = producerId
                        }
                        transaction.updateData(fields, forDocument: document)
                        return status
                    } catch let error as NSError {
                        errorPointer?.pointee = error
                        return nil
                    }
                }
            }, completion: { result, error in
                if let error {
                    continuation.resume(throwing: error)
                } else {
                    continuation.resume(returning: result as? ProducerOrderStatus)
                }
            })
        }
    }
}

/// Preparation counts only items for pickup. Paid lines and totals stay available in both views.
func buildReceivedOrdersSnapshot(
    from lines: [ReceivedOrderLineRecord],
    statusesByOrderId: [String: ProducerOrderStatus],
    purpose: ReceivedOrdersSnapshotPurpose
) -> ReceivedOrdersSnapshot {
    let productLines = purpose == .preparation ? lines.filter { !$0.skipsEcoBasketPickup } : lines
    return ReceivedOrdersSnapshot(
        byProductRows: buildReceivedOrdersProductRows(from: productLines),
        byMemberGroups: buildReceivedOrdersMemberGroups(from: lines, statusesByOrderId: statusesByOrderId),
        generalTotal: receivedOrdersGeneralTotal(from: lines)
    )
}

private func buildReceivedOrdersProductRows(from lines: [ReceivedOrderLineRecord]) -> [ReceivedOrdersProductRow] {
    let groups = Dictionary(grouping: lines) { line in
        ReceivedOrdersProductRow.Identity(
            productId: line.productId,
            isBulkWeight: line.bulkQuantityKg != nil,
            quantityUnit: line.quantityUnitSingular,
            packagingLine: line.packagingLine,
            containerQuantity: line.containerQuantity,
            measureQuantityPerUnit: line.measureQuantityPerUnit
        )
    }
    return groups
        .compactMap { key, grouped -> ReceivedOrdersProductRow? in
            guard let first = grouped.first else { return nil }
            let totalQuantity = grouped.reduce(0) { partial, line in partial + line.orderedQuantity }
            let subtotal = grouped.reduce(0) { partial, line in partial + line.subtotal }
            let isBulkWeight = key.packaging == .bulkWeight
            let bulkQuantityKg = isBulkWeight ? grouped.compactMap(\.bulkQuantityKg).reduce(0, +) : nil
            return ReceivedOrdersProductRow(
                productId: key.productId,
                productName: first.productName,
                productImageUrl: first.productImageUrl,
                companyName: first.companyName,
                packagingLine: isBulkWeight ? ProductContainerOption.bulk.singular : first.packagingLine,
                totalQuantity: totalQuantity,
                quantityUnitSingular: first.quantityUnitSingular,
                quantityUnitPlural: first.quantityUnitPlural,
                subtotal: subtotal,
                containerQuantity: first.containerQuantity,
                measureQuantityPerUnit: first.measureQuantityPerUnit,
                bulkQuantityKg: bulkQuantityKg
            )
        }
        .sorted(by: receivedProductRowsAreInOrder)
}

private func receivedProductRowsAreInOrder(_ lhs: ReceivedOrdersProductRow, _ rhs: ReceivedOrdersProductRow) -> Bool {
    let comparison = lhs.productName.localizedCaseInsensitiveCompare(rhs.productName)
    if comparison != .orderedSame {
        return comparison == .orderedAscending
    }
    let lhsIsBulk = lhs.bulkQuantityKg != nil
    let rhsIsBulk = rhs.bulkQuantityKg != nil
    if lhsIsBulk != rhsIsBulk {
        return rhsIsBulk
    }
    let packagingComparison = lhs.packagingLine.localizedCaseInsensitiveCompare(rhs.packagingLine)
    if packagingComparison != .orderedSame {
        return packagingComparison == .orderedAscending
    }
    if lhs.quantityUnitSingular != rhs.quantityUnitSingular {
        return lhs.quantityUnitSingular < rhs.quantityUnitSingular
    }
    if lhs.containerQuantity != rhs.containerQuantity {
        return lhs.containerQuantity < rhs.containerQuantity
    }
    if lhs.measureQuantityPerUnit != rhs.measureQuantityPerUnit {
        return lhs.measureQuantityPerUnit < rhs.measureQuantityPerUnit
    }
    return lhs.productId < rhs.productId
}

private func buildReceivedOrdersMemberGroups(
    from lines: [ReceivedOrderLineRecord],
    statusesByOrderId: [String: ProducerOrderStatus]
) -> [ReceivedOrdersMemberGroup] {
    Dictionary(grouping: lines, by: { "\($0.consumerId)|\($0.consumerDisplayName)" })
        .compactMap { key, grouped -> ReceivedOrdersMemberGroup? in
            guard let first = grouped.first else { return nil }
            let memberLines = buildReceivedOrdersMemberLines(from: grouped)
            let total = memberLines.reduce(0) { partial, line in partial + line.subtotal }
            return ReceivedOrdersMemberGroup(
                id: key,
                orderId: first.orderId,
                consumerDisplayName: first.consumerDisplayName,
                producerStatus: statusesByOrderId[first.orderId] ?? .unread,
                lines: memberLines,
                total: total
            )
        }
        .sorted { lhs, rhs in
            lhs.consumerDisplayName.localizedCaseInsensitiveCompare(rhs.consumerDisplayName) == .orderedAscending
        }
}

private func buildReceivedOrdersMemberLines(from lines: [ReceivedOrderLineRecord]) -> [ReceivedOrdersMemberLine] {
    lines.map { line in
        let bulkQuantityKg = line.bulkQuantityKg
        return ReceivedOrdersMemberLine(
            id: "\(line.orderId)|\(line.productId)",
            productName: line.productName,
            packagingLine: bulkQuantityKg != nil ? ProductContainerOption.bulk.singular : line.packagingLine,
            quantity: line.orderedQuantity,
            quantityUnitSingular: line.quantityUnitSingular,
            quantityUnitPlural: line.quantityUnitPlural,
            subtotal: line.subtotal,
            bulkQuantityKg: bulkQuantityKg,
            skipsEcoBasketPickup: line.skipsEcoBasketPickup
        )
    }.sorted { lhs, rhs in
        lhs.productName.localizedCaseInsensitiveCompare(rhs.productName) == .orderedAscending
    }
}

private func receivedOrdersGeneralTotal(from lines: [ReceivedOrderLineRecord]) -> Double {
    lines.reduce(0) { partial, line in
        partial + line.subtotal
    }
}

func receivedOrderStatus(from data: [String: Any], producerId: String) -> ProducerOrderStatus {
    let statusesByVendor = data["producerStatusesByVendor"] as? [String: Any] ?? [:]
    if let statusValue = statusesByVendor[producerId] as? String {
        return ProducerOrderStatus.from(statusValue)
    }
    return fallbackProducerOrderStatus(from: data, statusesByVendor: statusesByVendor)
}

/// Returns the fallback for vendors without a scoped status. The compatibility field is generally a
/// vendor mirror once its writer has a scoped status. A provenance marker preserves an earlier shared state.
func fallbackProducerOrderStatus(from data: [String: Any], statusesByVendor: [String: Any]) -> ProducerOrderStatus {
    if let lastWriter = data["producerStatusUpdatedBy"] as? String, statusesByVendor[lastWriter] is String,
       data["producerStatusLegacyGlobalActor"] as? String != lastWriter {
        return .unread
    }
    return ProducerOrderStatus.from(data["producerStatus"] as? String)
}
