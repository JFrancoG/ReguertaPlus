struct SettingsCalendarLoadFailure {
    let id: UInt64
    let context: ShiftsFeatureViewModel.SessionContext
}

extension ShiftsFeatureViewModel {
    var visibleSettingsCalendarLoadFailure: SettingsCalendarLoadFailure? {
        guard let failure = pendingSettingsCalendarLoadFailure, isCurrentSession(failure.context) else { return nil }
        return failure
    }

    @discardableResult
    func requestSettingsDeliveryCalendarRefresh() -> Task<Void, Never>? {
        guard let context = authorizedSessionContext else { return nil }
        let visit = deliveryCalendarSettingsVisit
        return Task {
            guard visit == deliveryCalendarSettingsVisit, isCurrentSession(context) else { return }
            await refreshDeliveryCalendar(for: context, settingsVisit: visit)
        }
    }

    func leaveDeliveryCalendarSettingsVisit() {
        deliveryCalendarSettingsVisit &+= 1
        pendingSettingsCalendarLoadFailure = nil
    }

    func dismissSettingsCalendarLoadFailure(id: UInt64) {
        guard visibleSettingsCalendarLoadFailure?.id == id else { return }
        pendingSettingsCalendarLoadFailure = nil
    }

    func reportDeliveryCalendarLoadFailure(context: SessionContext, operationID: UInt64, settingsVisit: UInt64?) {
        guard let settingsVisit, settingsVisit == deliveryCalendarSettingsVisit, context.session.member.isAdmin else {
            feedbackCenter.show(AccessL10nKey.feedbackUnableLoadData)
            return
        }
        pendingSettingsCalendarLoadFailure = SettingsCalendarLoadFailure(id: operationID, context: context)
    }
}
