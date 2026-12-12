import SwiftUI

extension HomeShellView {
    @ViewBuilder
    var homeRouteContent: some View {
        switch rootViewModel.homeDestination {
        case .dashboard:
            dashboardRoute
        case .shifts:
            shiftsRoute
        case .shiftCoverage:
            ShiftCoverageRouteView(model: rootViewModel.shiftsViewModel.coverage)
        case .shiftSwapRequest:
            shiftSwapRequestRoute
        case .shiftSwapSubmissionStatus:
            shiftSwapSubmissionStatusRoute
        case .bylaws:
            bylawsRoute
        case .news:
            newsListRoute
        case .notifications:
            notificationsListRoute
        case .products:
            productsRoute
        case .users:
            usersRoute
        case .myOrder:
            myOrderRoute
        case .myOrders:
            myOrdersHistoryRoute
        case .receivedOrders:
            receivedOrdersRoute
        case .receivedOrdersHistory:
            receivedOrdersHistoryRoute
        case .profile:
            sharedProfileRoute
        case .settings:
            settingsRoute
        case .publishNews:
            newsEditorRoute
        case .adminBroadcast:
            notificationEditorRoute
        }
    }
}
