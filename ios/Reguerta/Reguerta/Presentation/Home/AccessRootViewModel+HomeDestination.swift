extension AccessRootViewModel {
    func restoreNotificationsInboxVisitIfNeeded() {
        guard isHomeRoute, homeDestination == .notifications,
              newsNotificationsViewModel.notificationsInboxVisitID == nil,
              newsNotificationsViewModel.captureAuthorizedSessionContext() != nil else { return }
        let visitID = newsNotificationsViewModel.beginNotificationsInboxVisit()
        Task { await newsNotificationsViewModel.prepareNotificationsRoute(inboxVisitID: visitID) }
    }

    func handleHomeDestinationChange(from previousDestination: HomeDestination, to destination: HomeDestination) {
        guard previousDestination != destination else { return }
        invalidateHomeMyOrderEntryIntent()
        advanceShiftSwapRoute(from: previousDestination, to: destination)
        if previousDestination == .dashboard {
            homeOrderStateGeneration &+= 1
        }
        if previousDestination == .settings {
            productsViewModel.leaveCatalogVisibilitySettingsVisit()
            shiftsViewModel.leaveDeliveryCalendarSettingsVisit()
        }
        if previousDestination == .users {
            usersViewModel.leaveUsersListVisit()
            usersViewModel.leaveUsersEditorRoute()
            usersViewModel.dismissToggleActive()
        }
        if previousDestination == .receivedOrders {
            receivedOrdersViewModel.leaveStatusWriteFeedbackRoute()
        }
        if previousDestination == .notifications {
            newsNotificationsViewModel.leaveNotificationsRoute()
            Task { await newsNotificationsViewModel.markVisibleNotificationsReadOnExit() }
        }
        if previousDestination == .adminBroadcast {
            newsNotificationsViewModel.invalidateNotificationEditorTransition()
        }
        if previousDestination == .profile {
            sharedProfileViewModel.leaveProfileRoute()
        }
        leaveDestinationPresentation(from: previousDestination)
        if destination == .notifications {
            let visitID = newsNotificationsViewModel.beginNotificationsInboxVisit()
            if skipsNextNotificationsPreparation {
                skipsNextNotificationsPreparation = false
            } else {
                Task { await newsNotificationsViewModel.prepareNotificationsRoute(inboxVisitID: visitID) }
            }
        }
    }

    func leaveDestinationPresentation(from destination: HomeDestination) {
        switch destination {
        case .products: productsViewModel.leaveProductCatalogVisit()
        case .news: newsNotificationsViewModel.leaveNewsListRoute()
        case .publishNews: newsNotificationsViewModel.leaveNewsSaveFailureRoute()
        case .shiftCoverage: shiftsViewModel.coverage.leaveRoute()
        default: break
        }
    }

    var visibleUsersFeedbackDialog: UsersFeedbackDialog? {
        guard isHomeRoute, homeDestination == .users, !isHomeDrawerPresented, !showsHomeSignOutDialog,
              usersViewModel.canManageMembers, usersViewModel.pendingToggleMember == nil else { return nil }
        if let saveFailureID = usersViewModel.pendingMemberSaveFailureID {
            return .saveFailure(saveFailureID)
        }
        if usersViewModel.isEditorOpen {
            return usersViewModel.pendingDuplicateMemberEmailID.map(UsersFeedbackDialog.duplicateEmail)
        }
        return usersViewModel.pendingUsersLoadFailureID.map(UsersFeedbackDialog.loadFailure)
    }

    func closeUsersFeedbackDialog(_ dialog: UsersFeedbackDialog) {
        guard visibleUsersFeedbackDialog == dialog else { return }
        switch dialog {
        case .loadFailure(let id):
            usersViewModel.dismissUsersLoadFailure(id: id)
        case .duplicateEmail(let id):
            usersViewModel.dismissDuplicateMemberEmail(id: id)
        case .saveFailure(let id):
            usersViewModel.dismissMemberSaveFailure(id: id)
        }
    }

    var visibleNewsFeedbackDialog: NewsFeedbackDialog? {
        guard isHomeRoute else { return nil }
        if homeDestination == .publishNews, let save = newsNotificationsViewModel.newsSaveDialog {
            return save
        }
        guard !isHomeDrawerPresented, !showsHomeSignOutDialog else { return nil }
        if homeDestination == .publishNews {
            return newsNotificationsViewModel.newsImageUploadFailureDialog
                ?? newsNotificationsViewModel.newsDeletionFeedbackDialog(fromEditor: true)
                ?? newsNotificationsViewModel.newsPublicationFeedbackDialog(fromEditor: true)
        }
        guard homeDestination == .news, !hasVisibleNewsListConfirmation else { return nil }
        return newsNotificationsViewModel.newsDeletionFeedbackDialog(fromEditor: false)
            ?? newsNotificationsViewModel.newsPublicationFeedbackDialog(fromEditor: false)
            ?? newsNotificationsViewModel.newsLoadDialog
    }

    private var hasVisibleNewsListConfirmation: Bool {
        let news = newsNotificationsViewModel
        if let publication = news.newsPublicationConfirmation, publication.editor == nil {
            return true
        }
        guard let deletion = news.pendingNewsDeletion, deletion.editor == nil,
              news.isCurrentNewsDeletion(deletion) else { return false }
        return news.newsFeed.contains { $0.id == deletion.newsID }
    }

    func closeNewsFeedbackDialog(_ dialog: NewsFeedbackDialog) {
        guard visibleNewsFeedbackDialog == dialog else { return }
        switch dialog {
        case .confirmation:
            guard newsNotificationsViewModel.closeNewsSaveConfirmation() != nil else { return }
            homeDestination = .news
        case .failure(let id):
            newsNotificationsViewModel.dismissNewsSaveFailure(id: id)
        case .imageUploadFailure(let id):
            newsNotificationsViewModel.dismissNewsImageUploadFailure(id: id)
        case .loadFailure(let id):
            newsNotificationsViewModel.dismissNewsLoadFailure(id: id)
        case .deletion(let revision, let outcome):
            newsNotificationsViewModel.dismissNewsDeletionFeedback(revision: revision, outcome: outcome)
        case .publication(let id, _):
            newsNotificationsViewModel.dismissNewsPublicationFeedback(id: id)
        }
    }
}
