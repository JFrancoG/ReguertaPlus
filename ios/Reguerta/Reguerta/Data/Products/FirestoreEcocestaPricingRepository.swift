import FirebaseCore
import FirebaseFirestore

private struct FirestoreEcocestaScheduleDTO: Decodable {
    let schemaVersion: Int
    let baselinePriceCents: Int?
    let changes: [String: Int]
}

actor FirestoreEcocestaPricingRepository: EcocestaPricingRepository {
    private let storedDB: Firestore

    init(firebaseAppName: String) {
        guard let app = FirebaseApp.app(name: firebaseAppName) else {
            preconditionFailure("Firebase app is required for Ecocesta pricing")
        }
        self.storedDB = Firestore.firestore(app: app)
    }

    func schedule(environment: SessionEnvironment) async throws -> EcocestaPriceSchedule? {
        let resource = "ecocestaPricing.schedule"
        do {
            try Task.checkCancellation()
            let path = ReguertaFirestorePath(environment: environment)
                .documentPath(in: .ecocestaPricing, documentId: "schedule")
            let document = try await storedDB.document(path).getDocument(source: .server)
            try Task.checkCancellation()
            return try decodeEcocestaPriceSchedule(document)
        } catch {
            throw FirestoreRepositoryErrorMapper.map(error, resource: resource)
        }
    }
}

func decodeEcocestaPriceSchedule(_ document: DocumentSnapshot) throws -> EcocestaPriceSchedule? {
    guard document.exists else { return nil }
    let schedule = try document.data(as: FirestoreEcocestaScheduleDTO.self)
    guard schedule.schemaVersion == 1,
          schedule.baselinePriceCents.map(EcocestaPriceSchedule.validPriceCents.contains) ?? true,
          schedule.changes.allSatisfy({ week, cents in
              BusinessCalendar.isoWeekStart(for: week) != nil && EcocestaPriceSchedule.validPriceCents.contains(cents)
          }) else {
        throw RepositoryError.invalidData(resource: "ecocestaPricing.schedule")
    }
    return EcocestaPriceSchedule(baselinePriceCents: schedule.baselinePriceCents, changes: schedule.changes)
}
