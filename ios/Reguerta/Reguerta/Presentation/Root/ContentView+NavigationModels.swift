enum HomeDestination: String, Sendable {
    case dashboard
    case myOrder
    case myOrders
    case shifts
    case shiftCoverage
    case bylaws
    case shiftSwapRequest
    case shiftSwapSubmissionStatus
    case news
    case notifications
    case profile
    case settings
    case products
    case receivedOrders
    case receivedOrdersHistory
    case users
    case publishNews
    case adminBroadcast
}

extension HomeDestination {
    var titleKey: String {
        switch self {
        case .dashboard: AccessL10nKey.homeTitle
        case .myOrder: AccessL10nKey.myOrderListTitle
        case .myOrders: AccessL10nKey.myOrders
        case .shifts: AccessL10nKey.shifts
        case .shiftCoverage: "coverage.title"
        case .bylaws: AccessL10nKey.homeShellActionBylaws
        case .shiftSwapRequest: AccessL10nKey.shifts
        case .shiftSwapSubmissionStatus: AccessL10nKey.shiftSwapSubmissionStatusTitle
        case .news: AccessL10nKey.homeShellActionNews
        case .notifications: AccessL10nKey.homeShellNotifications
        case .profile: AccessL10nKey.homeShellActionProfile
        case .settings: AccessL10nKey.homeShellActionSettings
        case .products: AccessL10nKey.homeShellActionProducts
        case .receivedOrders: AccessL10nKey.homeShellActionReceivedOrders
        case .receivedOrdersHistory: AccessL10nKey.homeShellActionReceivedOrdersHistory
        case .users: AccessL10nKey.homeShellActionUsers
        case .publishNews: AccessL10nKey.homeShellActionPublishNews
        case .adminBroadcast: AccessL10nKey.homeShellActionAdminBroadcast
        }
    }

    var subtitleKey: String {
        switch self {
        case .dashboard: AccessL10nKey.homePlaceholderSubtitle
        case .myOrder: AccessL10nKey.homePlaceholderMyOrder
        case .myOrders: AccessL10nKey.homePlaceholderMyOrders
        case .shifts: AccessL10nKey.homePlaceholderShifts
        case .shiftCoverage: AccessL10nKey.homePlaceholderShifts
        case .bylaws: AccessL10nKey.bylawsSubtitle
        case .shiftSwapRequest, .shiftSwapSubmissionStatus: AccessL10nKey.homePlaceholderShifts
        case .news: AccessL10nKey.newsListSubtitle
        case .notifications: AccessL10nKey.notificationsListSubtitle
        case .profile: AccessL10nKey.homePlaceholderProfile
        case .settings: AccessL10nKey.homePlaceholderSettings
        case .products: AccessL10nKey.homePlaceholderProducts
        case .receivedOrders: AccessL10nKey.homePlaceholderReceivedOrders
        case .receivedOrdersHistory: AccessL10nKey.homePlaceholderReceivedOrdersHistory
        case .users: AccessL10nKey.homePlaceholderUsers
        case .publishNews: AccessL10nKey.newsEditorSubtitle
        case .adminBroadcast: AccessL10nKey.notificationsEditorSubtitle
        }
    }
}

enum StartupGateUIState: Equatable {
    case checking
    case ready
    case optionalUpdate(storeURL: String)
    case forcedUpdate(storeURL: String)
    case timedOut
    case unavailable
    case optionalDismissed

    var allowsContinuation: Bool {
        self == .ready || self == .optionalDismissed
    }
}
