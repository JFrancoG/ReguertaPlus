struct EcocestaPriceSettingsState {
    var weeks: [EcocestaPricingWeek]?
    var selectedWeekKey = ""
    var priceInput = ""
    var isLoading = false
    var isSaving = false
    var loadFailure: EcocestaPricingAdministrationError?
    var notice: Notice?

    enum Notice: Equatable {
        case saved(EcocestaPriceChange)
        case failed(EcocestaPricingAdministrationError)
    }

    var selectedWeek: EcocestaPricingWeek? {
        weeks?.first { $0.weekKey == selectedWeekKey }
    }

    var pendingChange: EcocestaPriceChange? {
        guard let selectedWeek, let cents = EcocestaPriceSchedule.decimalCents(from: priceInput),
              cents != selectedWeek.scheduledPriceCents else { return nil }
        return EcocestaPriceChange(weekKey: selectedWeek.weekKey, priceCents: cents)
    }

    mutating func applyWeeks(_ weeks: [EcocestaPricingWeek]) {
        self.weeks = weeks
        if selectedWeek == nil {
            selectedWeekKey = weeks.first?.weekKey ?? ""
        }
    }
}

@MainActor
extension ProductsRouteViewModel {
    var canManageEcocestaPrices: Bool {
        guard let session = authorizedSessionContext?.session else { return false }
        return ecocestaPricingAdministration != nil &&
            session.authenticatedMember.canManageMembers &&
            session.authenticatedMember.id == session.member.id
    }

    func loadEcocestaPriceSettings() async {
        guard let context = authorizedSessionContext, canManageEcocestaPrices,
              let ecocestaPricingAdministration, !ecocestaPriceSettings.isLoading,
              !ecocestaPriceSettings.isSaving else { return }
        ecocestaPriceSettings.isLoading = true
        ecocestaPriceSettings.loadFailure = nil
        defer {
            if isCurrentSession(context) {
                ecocestaPriceSettings.isLoading = false
            }
        }
        do {
            let weeks = try await ecocestaPricingAdministration.availableWeeks(
                environment: context.session.environment,
                authUID: context.session.principal.uid
            )
            guard !Task.isCancelled, isCurrentSession(context) else { return }
            ecocestaPriceSettings.applyWeeks(weeks)
        } catch is CancellationError {
            return
        } catch {
            guard isCurrentSession(context) else { return }
            ecocestaPriceSettings.loadFailure = error as? EcocestaPricingAdministrationError ?? .unavailable
        }
    }

    func scheduleEcocestaPrice() async {
        guard let context = authorizedSessionContext, canManageEcocestaPrices,
              let ecocestaPricingAdministration, let change = ecocestaPriceSettings.pendingChange,
              !ecocestaPriceSettings.isLoading, !ecocestaPriceSettings.isSaving else { return }
        ecocestaPriceSettings.isSaving = true
        defer {
            if isCurrentSession(context) {
                ecocestaPriceSettings.isSaving = false
            }
        }
        do {
            let weeks = try await ecocestaPricingAdministration.schedule(
                change,
                environment: context.session.environment,
                authUID: context.session.principal.uid
            ) {
                guard self.isCurrentSession(context), self.canManageEcocestaPrices else {
                    throw CancellationError()
                }
            }
            guard !Task.isCancelled, isCurrentSession(context) else { return }
            ecocestaPriceSettings.applyWeeks(weeks)
            ecocestaPriceSettings.priceInput = ""
            ecocestaPriceSettings.notice = .saved(change)
        } catch is CancellationError {
            return
        } catch {
            guard isCurrentSession(context) else { return }
            let failure = error as? EcocestaPricingAdministrationError ?? .unavailable
            ecocestaPriceSettings.notice = .failed(failure)
            if failure == .weekAlreadyOpen {
                ecocestaPriceSettings.weeks = nil
            }
        }
    }

    func dismissEcocestaPriceNotice() async {
        let reload = ecocestaPriceSettings.notice == .failed(.weekAlreadyOpen)
        ecocestaPriceSettings.notice = nil
        if reload {
            await loadEcocestaPriceSettings()
        }
    }
}
