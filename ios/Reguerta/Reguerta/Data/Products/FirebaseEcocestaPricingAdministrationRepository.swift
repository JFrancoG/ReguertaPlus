private enum EcocestaPricingActionDTO: String, Encodable {
    case context
    case schedule
}

private struct EcocestaPricingRequestDTO: Encodable {
    let environment: SessionEnvironment
    let action: EcocestaPricingActionDTO
    var weekKey: String?
    var priceCents: Int?
}

private struct EcocestaPricingWeekDTO: Decodable {
    let weekKey: String
    let ordersOpenAtMillis: Int64
    let priceCents: Int?
    let scheduledPriceCents: Int?
}

private struct EcocestaPricingResponseDTO: Decodable {
    let ok: Bool
    let weeks: [EcocestaPricingWeekDTO]
}

@MainActor
struct FirebaseEcocestaPricingAdministrationRepository: EcocestaPricingAdministrationRepository {
    let client: AuthenticatedFirebaseFunctionsClient

    func availableWeeks(environment: SessionEnvironment, authUID: String) async throws -> [EcocestaPricingWeek] {
        try await submit(EcocestaPricingRequestDTO(environment: environment, action: .context), authUID: authUID)
    }

    func schedule(
        _ change: EcocestaPriceChange,
        environment: SessionEnvironment,
        authUID: String,
        validateAuthorization: @MainActor () throws -> Void
    ) async throws -> [EcocestaPricingWeek] {
        try await submit(
            EcocestaPricingRequestDTO(
                environment: environment,
                action: .schedule,
                weekKey: change.weekKey,
                priceCents: change.priceCents
            ),
            authUID: authUID,
            validateAuthorization: validateAuthorization
        )
    }

    private func submit(
        _ request: EcocestaPricingRequestDTO,
        authUID: String,
        validateAuthorization: @MainActor () throws -> Void = {}
    ) async throws -> [EcocestaPricingWeek] {
        let response: EcocestaPricingResponseDTO
        do {
            response = try await client.post(
                function: .ecocestaPriceSchedule,
                body: request,
                response: EcocestaPricingResponseDTO.self,
                expectedAuthUID: authUID,
                validateAuthorization: validateAuthorization
            )
        } catch FirebaseFunctionClientError.cancelled {
            throw CancellationError()
        } catch let FirebaseFunctionClientError.conflict(code, _) {
            throw Self.map(code)
        } catch let FirebaseFunctionClientError.http(_, code, _) {
            throw Self.map(code)
        } catch {
            throw EcocestaPricingAdministrationError.unavailable
        }
        let weekKeys = response.weeks.map(\.weekKey)
        guard response.ok,
              Set(weekKeys).count == weekKeys.count,
              response.weeks.allSatisfy({ BusinessCalendar.isoWeekStart(for: $0.weekKey) != nil }) else {
            throw EcocestaPricingAdministrationError.unavailable
        }
        return response.weeks.sorted { $0.weekKey < $1.weekKey }.map {
            EcocestaPricingWeek(
                weekKey: $0.weekKey,
                ordersOpenAtMillis: $0.ordersOpenAtMillis,
                priceCents: $0.priceCents,
                scheduledPriceCents: $0.scheduledPriceCents
            )
        }
    }

    private static func map(_ code: String) -> EcocestaPricingAdministrationError {
        switch code {
        case "ecocesta_week_open": .weekAlreadyOpen
        case "ecocesta_legacy_price_conflict": .incompatibleLegacyPrices
        case "invalid_ecocesta_price_schedule": .invalidSchedule
        default: .unavailable
        }
    }
}
