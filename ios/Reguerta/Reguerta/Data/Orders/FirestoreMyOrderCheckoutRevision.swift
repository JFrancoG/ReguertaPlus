import FirebaseFirestore

/// Captures the saved checkout revision without carrying untyped Firestore fields into the transaction.
struct MyOrderCheckoutRevision: Equatable {
    let createdAt: Timestamp?
    let deliveryDate: Timestamp?
    let updatedAt: Timestamp?
    let confirmedAt: Timestamp?
    let consumerStatus: String?
    let total: Double?
    let totalsByVendor: [String: Double?]?
}

extension MyOrderCheckoutRevision {
    init(data: [String: Any]) {
        createdAt = data["createdAt"] as? Timestamp
        deliveryDate = data["deliveryDate"] as? Timestamp
        updatedAt = data["updatedAt"] as? Timestamp
        confirmedAt = data["confirmedAt"] as? Timestamp
        consumerStatus = data["consumerStatus"] as? String
        total = receivedOrderDouble(from: data["total"])
        totalsByVendor = (data["totalsByVendor"] as? [String: Any])?.mapValues { receivedOrderDouble(from: $0) }
    }
}
