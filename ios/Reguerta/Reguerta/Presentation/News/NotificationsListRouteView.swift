import SwiftUI

struct NotificationsListRouteView: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    let tokens: ReguertaDesignTokens
    let viewModel: NewsNotificationsFeatureViewModel
    let notificationDateText: (NotificationEvent) -> String
    let onToggleShiftDetail: (String) -> Void

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            LazyVStack(alignment: .leading, spacing: tokens.spacing.lg) {
                if viewModel.isLoadingNotifications {
                    reguertaCard {
                        Text(LocalizedStringKey(AccessL10nKey.notificationsLoading))
                            .font(tokens.typography.bodySecondary)
                    }
                } else if case let .failed(operationID) = viewModel.notificationsInboxState {
                    feedNoticeCard(LocalizedStringKey(AccessL10nKey.notificationsLoadFailure), tokens: tokens) {
                        retryButton(failedOperationID: operationID)
                    }
                } else if viewModel.notificationsInboxState == .loaded, viewModel.notificationsFeed.isEmpty {
                    feedNoticeCard(LocalizedStringKey(AccessL10nKey.notificationsEmptyState), tokens: tokens)
                }

                ForEach(viewModel.notificationListItems) { item in
                    NotificationListItemView(
                        tokens: tokens,
                        item: item,
                        dateText: notificationDateText(item.notification),
                        shiftDetail: viewModel.notificationShiftDetail?.eventID == item.id
                            ? viewModel.notificationShiftDetail
                            : nil,
                        isLoadingShiftDetail: viewModel.loadingNotificationDetailEventID == item.id,
                        session: viewModel.currentSession,
                        onToggleShiftDetail: {
                            onToggleShiftDetail(item.id)
                        }
                    )
                }
            }
            .padding(.bottom, tokens.spacing.sm)
        }
        .scrollDismissesKeyboard(.interactively)
    }

    @ViewBuilder private func retryButton(failedOperationID: UInt64) -> some View {
        let button = reguertaButton(
            LocalizedStringKey(AccessL10nKey.notificationsRetryAction),
            variant: .primary,
            horizontalContentPadding: tokens.spacing.sm,
            accessibilityIdentifier: "notifications.inbox.retry"
        ) {
            Task { await viewModel.retryNotificationsInboxLoad(failedOperationID: failedOperationID) }
        }
        .multilineTextAlignment(.center)
        if dynamicTypeSize.isAccessibilitySize {
            button
        } else {
            button
                .containerRelativeFrame(.horizontal) { width, _ in max(0, width - 2 * tokens.spacing.lg) * 0.5 }
                .frame(maxWidth: .infinity)
        }
    }
}
