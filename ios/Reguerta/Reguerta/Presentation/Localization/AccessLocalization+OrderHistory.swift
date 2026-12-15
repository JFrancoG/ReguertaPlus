import Foundation

extension AccessL10nKey {
    static let orderHistoryTitle = "order_history.title"
    static let orderHistoryWeek = "order_history.week"
    static let orderHistoryWeekShort = "order_history.week_short"
    static let orderHistoryChooseWeek = "order_history.choose_week"
    static let orderHistoryPreviousWeek = "order_history.previous_week"
    static let orderHistoryNextWeek = "order_history.next_week"
    static let orderHistorySelect = "order_history.select"
    static let orderHistoryEmpty = "order_history.empty"
    static let orderHistoryError = "order_history.error"
    static let orderHistoryRetry = "order_history.retry"
    static let orderHistoryProducerTotalFormat = "order_history.producer_total_format"
    static let orderHistoryOrderTotalFormat = "order_history.order_total_format"
    static let orderHistoryQuantitySingle = "order_history.quantity_single"
    static let orderHistoryQuantityPluralFormat = "order_history.quantity_plural_format"

    static let receivedOrdersHistoryTitle = "received_orders.history.title"
    static let receivedOrdersTitle = "received_orders.title"
    static let receivedOrdersTabsTitle = "received_orders.tabs.title"
    static let receivedOrdersTabByProduct = "received_orders.tab.by_product"
    static let receivedOrdersTabByMember = "received_orders.tab.by_member"
    static let receivedOrdersProducerOnlyTitle = "received_orders.producer_only.title"
    static let receivedOrdersProducerOnlyBody = "received_orders.producer_only.body"
    static let receivedOrdersWindowClosedTitle = "received_orders.window_closed.title"
    static let receivedOrdersWindowClosedBody = "received_orders.window_closed.body"
    static let receivedOrdersEmptyTitle = "received_orders.empty.title"
    static let receivedOrdersEmptyBodyFormat = "received_orders.empty.body_format"
    static let receivedOrdersNoProductsToPrepare = "received_orders.empty.products"
    static let receivedOrdersMemberNoPickup = "received_orders.member.no_pickup"
    static let receivedOrdersHistoryEmpty = "received_orders.history.empty"
    static let receivedOrdersErrorTitle = "received_orders.error.title"
    static let receivedOrdersErrorBody = "received_orders.error.body"
    static let receivedOrdersRetry = "received_orders.retry"
    static let receivedOrdersStatusPermissionDenied = "received_orders.status.permission_denied"
    static let receivedOrdersStatusFailure = "received_orders.status.failure"
    static let receivedOrdersStatusMarkDeliveredFailure = "received_orders.status.mark_delivered_failure"
    static let receivedOrdersStatusMarkPreparedFailure = "received_orders.status.mark_prepared_failure"
    static let receivedOrdersStatusMarkReceivedFailure = "received_orders.status.mark_received_failure"
    static let receivedOrdersStatusSaveError = "received_orders.status.save_error"
    static let receivedOrdersStatusSaving = "received_orders.status.saving"
    static let receivedOrdersMarkDelivered = "received_orders.status.mark_delivered"
    static let receivedOrdersMarkPrepared = "received_orders.status.mark_prepared"
    static let receivedOrdersReturnToReceived = "received_orders.status.return_to_received"
    static let receivedOrdersStatusPending = "received_orders.status.pending"
    static let receivedOrdersStatusReceived = "received_orders.status.received"
    static let receivedOrdersStatusPrepared = "received_orders.status.prepared"
    static let receivedOrdersStatusDelivered = "received_orders.status.delivered"
    static let receivedOrdersStatusFormat = "received_orders.status.format"
    static let receivedOrdersMemberTotalFormat = "received_orders.member_total_format"
    static let receivedOrdersGeneralTotalFormat = "received_orders.general_total_format"
}

func localizedReceivedOrdersTabTitle(_ tab: ReceivedOrdersTab) -> String {
    switch tab {
    case .byProduct:
        l10n(AccessL10nKey.receivedOrdersTabByProduct)
    case .byMember:
        l10n(AccessL10nKey.receivedOrdersTabByMember)
    }
}

func localizedProducerOrderStatusTitle(_ status: ProducerOrderStatus) -> String {
    switch status {
    case .unread, .read:
        l10n(AccessL10nKey.receivedOrdersStatusPending)
    case .prepared:
        l10n(AccessL10nKey.receivedOrdersStatusPrepared)
    case .delivered:
        l10n(AccessL10nKey.receivedOrdersStatusDelivered)
    }
}

func localizedReceivedOrderStatusTitle(_ status: ProducerOrderStatus) -> String {
    switch status {
    case .unread, .read:
        l10n(AccessL10nKey.receivedOrdersStatusReceived)
    case .prepared, .delivered:
        localizedProducerOrderStatusTitle(status)
    }
}
