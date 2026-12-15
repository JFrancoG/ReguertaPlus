package com.reguerta.user.presentation.home

import com.reguerta.user.R
import com.reguerta.user.presentation.root.MyOrderFreshnessUiState

enum class HomeDestination {
    DASHBOARD,
    MY_ORDER,
    MY_ORDERS,
    SHIFTS,
    SHIFT_COVERAGE,
    BYLAWS,
    SHIFT_SWAP_REQUEST,
    NEWS,
    NOTIFICATIONS,
    PROFILE,
    SETTINGS,
    PRODUCTS,
    RECEIVED_ORDERS,
    RECEIVED_ORDERS_HISTORY,
    USERS,
    PUBLISH_NEWS,
    ADMIN_BROADCAST,
}

internal fun HomeDestination.titleRes(): Int = when (this) {
    HomeDestination.DASHBOARD -> R.string.home_title
    HomeDestination.MY_ORDER -> R.string.my_order_shell_title
    HomeDestination.MY_ORDERS -> R.string.my_orders_history_title
    HomeDestination.SHIFTS -> R.string.module_shifts
    HomeDestination.SHIFT_COVERAGE -> R.string.coverage_title
    HomeDestination.BYLAWS -> R.string.home_shell_action_bylaws
    HomeDestination.SHIFT_SWAP_REQUEST -> R.string.shift_swap_request_screen_title
    HomeDestination.NEWS -> R.string.home_shell_action_news
    HomeDestination.NOTIFICATIONS -> R.string.home_shell_notifications
    HomeDestination.PROFILE -> R.string.home_shell_action_profile
    HomeDestination.SETTINGS -> R.string.home_shell_action_settings
    HomeDestination.PRODUCTS -> R.string.products_catalog_title
    HomeDestination.RECEIVED_ORDERS -> R.string.home_shell_action_received_orders
    HomeDestination.RECEIVED_ORDERS_HISTORY -> R.string.home_shell_action_received_orders_history
    HomeDestination.USERS -> R.string.users_list_title
    HomeDestination.PUBLISH_NEWS -> R.string.home_shell_action_publish_news
    HomeDestination.ADMIN_BROADCAST -> R.string.home_shell_action_admin_broadcast
}

internal fun HomeDestination.subtitleRes(): Int = when (this) {
    HomeDestination.DASHBOARD -> R.string.home_placeholder_subtitle
    HomeDestination.MY_ORDER -> R.string.home_placeholder_my_order
    HomeDestination.MY_ORDERS -> R.string.home_placeholder_my_orders
    HomeDestination.SHIFTS -> R.string.home_placeholder_shifts
    HomeDestination.SHIFT_COVERAGE -> R.string.coverage_title
    HomeDestination.BYLAWS -> R.string.bylaws_subtitle
    HomeDestination.SHIFT_SWAP_REQUEST -> R.string.shift_swap_request_screen_subtitle
    HomeDestination.NEWS -> R.string.news_list_subtitle
    HomeDestination.NOTIFICATIONS -> R.string.notifications_list_subtitle
    HomeDestination.PROFILE -> R.string.home_placeholder_profile
    HomeDestination.SETTINGS -> R.string.home_placeholder_settings
    HomeDestination.PRODUCTS -> R.string.home_placeholder_products
    HomeDestination.RECEIVED_ORDERS -> R.string.home_placeholder_received_orders
    HomeDestination.RECEIVED_ORDERS_HISTORY -> R.string.home_placeholder_received_orders_history
    HomeDestination.USERS -> R.string.home_placeholder_users
    HomeDestination.PUBLISH_NEWS -> R.string.news_editor_subtitle
    HomeDestination.ADMIN_BROADCAST -> R.string.notifications_editor_subtitle
}

internal fun HomeDestination.backDestination(): HomeDestination = when (this) {
    HomeDestination.PUBLISH_NEWS -> HomeDestination.NEWS
    HomeDestination.SHIFT_SWAP_REQUEST -> HomeDestination.SHIFTS
    HomeDestination.SHIFT_COVERAGE -> HomeDestination.SHIFTS
    else -> HomeDestination.DASHBOARD
}

internal fun restoredHomeDestination(savedName: String): HomeDestination =
    HomeDestination.entries
        .firstOrNull { destination -> destination.name == savedName }
        ?.takeUnless { destination -> destination == HomeDestination.MY_ORDER }
        ?: HomeDestination.DASHBOARD

internal fun shouldNavigateToMyOrder(
    pendingGeneration: Long?,
    completedGeneration: Long?,
    freshnessState: MyOrderFreshnessUiState,
    receiptIsCurrent: Boolean,
): Boolean = pendingGeneration != null &&
    pendingGeneration == completedGeneration &&
    freshnessState == MyOrderFreshnessUiState.Ready &&
    receiptIsCurrent

internal fun MyOrderFreshnessUiState.allowsMyOrderEntryRequest(): Boolean =
    this != MyOrderFreshnessUiState.Checking

internal fun shouldHideHomeShellTitle(
    destination: HomeDestination,
    isMyOrderCartVisible: Boolean,
    isMyOrderReadOnlyMode: Boolean,
): Boolean = when (destination) {
    HomeDestination.MY_ORDER -> !isMyOrderCartVisible || isMyOrderReadOnlyMode
    HomeDestination.RECEIVED_ORDERS -> true
    else -> false
}
