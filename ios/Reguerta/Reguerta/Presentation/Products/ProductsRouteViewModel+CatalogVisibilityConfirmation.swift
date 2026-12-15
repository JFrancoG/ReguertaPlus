struct CatalogVisibilityConfirmation {
    enum Outcome: Equatable {
        case saved(catalogEnabled: Bool)
        case failed(requestedCatalogEnabled: Bool)

        var expectedCatalogEnabled: Bool {
            switch self {
            case .saved(let enabled): enabled
            case .failed(let requestedEnabled): !requestedEnabled
            }
        }
    }

    let id: UInt64
    let sessionEpoch: UInt64
    let outcome: Outcome
}

extension ProductsRouteViewModel {
    var visibleCatalogVisibilityConfirmation: CatalogVisibilityConfirmation? {
        guard let confirmation = catalogVisibilityConfirmation,
              let context = authorizedSessionContext,
              confirmation.sessionEpoch == context.generation,
              context.session.member.isProducer,
              context.session.member.producerCatalogEnabled == confirmation.outcome.expectedCatalogEnabled else {
            return nil
        }
        return confirmation
    }

    func requestVacationModeChange(_ enabled: Bool) {
        guard let context = authorizedSessionContext else { return }
        let settingsVisit = catalogVisibilitySettingsVisitRevision
        Task {
            guard settingsVisit == catalogVisibilitySettingsVisitRevision, isCurrentSession(context) else { return }
            await setVacationModeEnabled(enabled, settingsVisit: settingsVisit)
        }
    }

    func leaveCatalogVisibilitySettingsVisit() {
        catalogVisibilitySettingsVisitRevision &+= 1
        catalogVisibilityConfirmation = nil
    }

    func dismissCatalogVisibilityConfirmation(id: UInt64) {
        guard visibleCatalogVisibilityConfirmation?.id == id else { return }
        catalogVisibilityConfirmation = nil
    }

    func setVacationModeEnabled(_ isEnabled: Bool, settingsVisit: UInt64? = nil) async {
        guard let context = authorizedSessionContext else { return }
        let session = context.session
        guard session.member.isProducer else { return }
        let catalogEnabled = !isEnabled
        guard session.member.producerCatalogEnabled != catalogEnabled else { return }
        guard let visibilityOperationId = beginCatalogVisibilityOperation() else { return }

        defer { finishCatalogVisibilityOperation(visibilityOperationId) }
        let updatedMember: Member
        do {
            updatedMember = try await memberRepository.updateOwnProducerCatalogEnabled(
                member: session.member,
                enabled: catalogEnabled,
                environment: session.environment
            )
            try Task.checkCancellation()
        } catch is CancellationError {
            return
        } catch {
            reportCatalogVisibilitySaveFailure(
                catalogEnabled: catalogEnabled,
                settingsVisit: settingsVisit,
                operationID: visibilityOperationId,
                context: context
            )
            return
        }
        guard isCurrentSession(context) else { return }
        let locallyUpdatedMembers = session.members.map { member in
            member.id == updatedMember.id ? updatedMember : member
        }
        sessionViewModel.applyUpdatedAuthorizedMember(updatedMember, members: locallyUpdatedMembers)
        guard syncCurrentSessionFromSessionViewModel(from: context) else { return }
        if settingsVisit == catalogVisibilitySettingsVisitRevision,
           updatedMember.producerCatalogEnabled == catalogEnabled {
            catalogVisibilityConfirmation = CatalogVisibilityConfirmation(
                id: visibilityOperationId,
                sessionEpoch: context.generation,
                outcome: .saved(catalogEnabled: catalogEnabled)
            )
        }
        await refreshOrderingProducts()
    }

    private func reportCatalogVisibilitySaveFailure(
        catalogEnabled: Bool,
        settingsVisit: UInt64?,
        operationID: UInt64,
        context: ProductsRouteSessionContext
    ) {
        guard isCurrentSession(context) else { return }
        if settingsVisit == catalogVisibilitySettingsVisitRevision {
            catalogVisibilityConfirmation = CatalogVisibilityConfirmation(
                id: operationID,
                sessionEpoch: context.generation,
                outcome: .failed(requestedCatalogEnabled: catalogEnabled)
            )
        } else {
            feedbackCenter.show(AccessL10nKey.feedbackUnableSaveChanges)
        }
    }

    private func beginCatalogVisibilityOperation() -> UInt64? {
        guard activeCatalogVisibilityOperationId == nil, !isUpdatingCatalogVisibility else { return nil }
        nextCatalogVisibilityOperationId += 1
        activeCatalogVisibilityOperationId = nextCatalogVisibilityOperationId
        isUpdatingCatalogVisibility = true
        return nextCatalogVisibilityOperationId
    }

    private func finishCatalogVisibilityOperation(_ operationId: UInt64) {
        guard activeCatalogVisibilityOperationId == operationId else { return }
        activeCatalogVisibilityOperationId = nil
        isUpdatingCatalogVisibility = false
    }
}
