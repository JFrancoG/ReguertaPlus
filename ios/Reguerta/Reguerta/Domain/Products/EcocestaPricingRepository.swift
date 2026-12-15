import Foundation

struct EcocestaPriceSchedule: Equatable {
    let baselinePriceCents: Int?
    let changes: [String: Int]

    static let validPriceCents = 1...99_999_999

    /// Resolves the latest amount effective for the supplied Madrid order week.
    func priceCents(for weekKey: String) -> Int? {
        guard let effectiveWeek = changes.keys.filter({ $0 <= weekKey }).max() else {
            return baselinePriceCents
        }
        return changes[effectiveWeek]
    }

    /// Preserves the existing agreed amount before the first schedule is installed.
    static func agreedLegacyPriceCents(in products: [Product]) -> Int? {
        let baskets = products.filter { $0.isEcoBasket && !$0.archived }
        guard let price = baskets.first?.price,
              baskets.allSatisfy({ $0.price == price }),
              let cents = decimalCents(from: String(price)) else { return nil }
        return cents
    }

    static func decimalCents(from input: String) -> Int? {
        let normalized = input.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: ",", with: ".")
        let pieces = normalized.split(separator: ".", omittingEmptySubsequences: false)
        guard (1...2).contains(pieces.count),
              let whole = pieces.first, !whole.isEmpty,
              whole.allSatisfy({ $0.isASCII && $0.isNumber }),
              let wholeEuros = Int(whole), wholeEuros <= validPriceCents.upperBound / 100 else { return nil }
        let fraction = pieces.count == 2 ? pieces[1] : ""
        guard fraction.count <= 2, fraction.allSatisfy({ $0.isASCII && $0.isNumber }) else { return nil }
        let fractionCents = (Int(fraction) ?? 0) * (fraction.count == 1 ? 10 : 1)
        let cents = wholeEuros * 100 + fractionCents
        return validPriceCents.contains(cents) ? cents : nil
    }
}

protocol EcocestaPricingRepository: Sendable {
    /// Returns nil for an uninitialized schedule. Transport failures must propagate to the caller.
    func schedule(environment: SessionEnvironment) async throws -> EcocestaPriceSchedule?
}

struct UnscheduledEcocestaPricingRepository: EcocestaPricingRepository {
    func schedule(environment: SessionEnvironment) async throws -> EcocestaPriceSchedule? {
        nil
    }
}

struct EcocestaPricingWeek: Equatable, Identifiable {
    let weekKey: String
    let ordersOpenAtMillis: Int64
    let priceCents: Int?
    let scheduledPriceCents: Int?

    var id: String { weekKey }
}

struct EcocestaPriceChange: Equatable {
    let weekKey: String
    let priceCents: Int
}

enum EcocestaPricingAdministrationError: Error, Equatable {
    case weekAlreadyOpen
    case incompatibleLegacyPrices
    case invalidSchedule
    case unavailable
}

@MainActor
protocol EcocestaPricingAdministrationRepository {
    func availableWeeks(environment: SessionEnvironment, authUID: String) async throws -> [EcocestaPricingWeek]

    func schedule(
        _ change: EcocestaPriceChange,
        environment: SessionEnvironment,
        authUID: String,
        validateAuthorization: @MainActor () throws -> Void
    ) async throws -> [EcocestaPricingWeek]
}
