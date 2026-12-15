extension AccessRootViewModel {
    var visibleNotificationDetailFailureID: UInt64? {
        guard isHomeRoute, homeDestination == .notifications else { return nil }
        return newsNotificationsViewModel.visibleNotificationDetailFailureID
    }

    var isNotificationSendConfirmationVisible: Bool {
        isHomeRoute && homeDestination == .adminBroadcast &&
            newsNotificationsViewModel.isNotificationSendConfirmationPresented
    }

    var visibleNotificationSendFailureID: UInt64? {
        guard isHomeRoute, homeDestination == .adminBroadcast,
              !isHomeDrawerPresented, !showsHomeSignOutDialog else { return nil }
        return newsNotificationsViewModel.pendingNotificationSendFailureID
    }

    func closeNotificationSendDialog() {
        guard isNotificationSendConfirmationVisible else { return }
        newsNotificationsViewModel.closeNotificationSendConfirmation()
        homeDestination = .notifications
    }

    func openShiftNotificationPush(eventID: String) async -> Bool {
        if ShiftNotificationPushReference(eventID: eventID).isCoverage {
            guard isHomeRoute else { return false }
            let coverage = shiftsViewModel.coverage
            await coverage.refreshAccess()
            guard !Task.isCancelled else { return false }
            guard coverage.hasResolvedCurrentAccess, let access = coverage.access else { return false }
            guard access.enabled, coverage.isEnabled else { return true }
            coverage.acceptPush(ShiftNotificationPushReference(eventID: eventID))
            homeDestination = .shiftCoverage
            return true
        }
        guard isHomeRoute,
              newsNotificationsViewModel.captureAuthorizedSessionContext() != nil else {
            return false
        }

        if homeDestination != .notifications {
            skipsNextNotificationsPreparation = true
            homeDestination = .notifications
        }
        guard let visitID = newsNotificationsViewModel.notificationsInboxVisitID else { return false }
        await newsNotificationsViewModel.prepareNotificationsRoute(inboxVisitID: visitID, openingEventID: eventID)
        return true
    }
}
