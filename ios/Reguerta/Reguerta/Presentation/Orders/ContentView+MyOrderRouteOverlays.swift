import SwiftUI

extension MyOrderRouteView {
    var searchOverlay: some View {
        let shape = Capsule()

        return searchOverlayContent
            .background {
                if #available(iOS 26.0, *) {
                    shape
                        .fill(tokens.colors.surfacePrimary.opacity(0.18))
                        .glassEffect(
                            .regular
                                .tint(tokens.colors.surfaceSecondary.opacity(0.18))
                                .interactive(true),
                            in: shape
                        )
                } else {
                    shape
                        .fill(.ultraThinMaterial)
                }
            }
            .overlay(
                shape.stroke(tokens.colors.borderSubtle.opacity(0.58), lineWidth: 1)
            )
            .shadow(color: .black.opacity(0.16), radius: tokens.radius.lg, y: tokens.spacing.sm)
            .padding(.horizontal, tokens.spacing.md)
            .padding(.bottom, tokens.spacing.sm)
    }

    var searchOverlayContent: some View {
        HStack(spacing: tokens.spacing.sm) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: tokens.icons.prominent, weight: .medium))
                .foregroundStyle(tokens.colors.textSecondary)
            TextField(
                LocalizedStringKey(AccessL10nKey.myOrderListSearch),
                text: Binding(
                    get: { viewModel.searchQuery },
                    set: { viewModel.searchQuery = $0 }
                )
            )
                .font(tokens.typography.titleCard)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .accessibilityIdentifier("myOrder.searchField")
            if viewModel.searchQuery.isNotEmpty {
                Button {
                    viewModel.clearSearch()
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(tokens.colors.textSecondary)
                        .frame(
                            minWidth: tokens.layout.minimumTouchTarget,
                            minHeight: tokens.layout.minimumTouchTarget
                        )
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(LocalizedStringKey(AccessL10nKey.commonClear))
                .accessibilityIdentifier("myOrder.searchClearButton")
            }
        }
        .frame(minHeight: OrderAdaptiveLayoutMetrics.searchMinimumHeight)
        .padding(.horizontal, tokens.spacing.lg)
        .contentShape(Capsule())
    }

    var cartOverlay: some View {
        VStack(spacing: tokens.spacing.sm) {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                cartOverlayHeader
                cartOverlayProductsList
            }
            .padding(.horizontal, tokens.spacing.lg)

            cartOverlayCheckoutFooter
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background {
            tokens.colors.surfacePrimary
                .ignoresSafeArea(.container, edges: .bottom)
                .containerRelativeFrame(.horizontal)
        }
        .allowsHitTesting(viewModel.isCartVisible)
        .accessibilityIdentifier("myOrder.cartOverlay")
    }

    var cartOverlayHeader: some View {
        HStack(spacing: tokens.spacing.sm) {
            Spacer(minLength: 0)
            Text(
                l10n(
                    AccessL10nKey.myOrderProducerSubtotalFormat,
                    viewModel.cartTotal.euroCurrencyText(locale: presentationLocale)
                )
            )
                .font(tokens.typography.titleCard.weight(.semibold))
                .foregroundStyle(tokens.colors.actionPrimary)
                .lineLimit(1)
                .minimumScaleFactor(0.78)
        }
    }

    var cartOverlayProductsList: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: tokens.spacing.sm) {
                ForEach(viewModel.selectedProducts) { product in
                    selectedProductCard(product)
                }
            }
        }
    }

    @ViewBuilder
    var cartOverlayCheckoutFooter: some View {
        if !viewModel.isReadOnlyConfirmedView {
            if !viewModel.isCheckoutWindowOpen {
                Text("my_order.checkout.order_window_closed")
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, tokens.spacing.lg)
            }
            reguertaFloatingActionButton(
                verbatim: viewModel.finalizeCheckoutTitle,
                isEnabled: viewModel.canSubmitCheckout,
                accessibilityIdentifier: "myOrder.checkoutButton"
            ) {
                Task {
                    await viewModel.validateCheckout()
                }
            }
        }
    }

    func closeCartOverlay() {
        withAnimation(myOrderCartOverlayAnimation) {
            viewModel.closeCartOverlay()
        }
    }

    @ViewBuilder func selectedProductCard(_ product: Product) -> some View {
        let quantity = viewModel.quantity(for: product)

        reguertaListItemCard {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                HStack(alignment: .center, spacing: tokens.spacing.md) {
                    productImage(product, size: OrderAdaptiveLayoutMetrics.cartProductImageSize)
                    selectedProductDetails(product, quantity: quantity)
                }
                if product.isEcoBasket, quantity > 0, !viewModel.isReadOnlyMode {
                    ecoBasketNoPickupToggle(for: product)
                }
            }
            .padding(.horizontal, tokens.spacing.md)
            .padding(.vertical, tokens.spacing.lg)
        }
    }

    private func selectedProductDetails(_ product: Product, quantity: Int) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.md) {
            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                Text(product.name)
                    .font(tokens.typography.body.weight(.semibold))
                    .foregroundStyle(tokens.colors.textPrimary)
                    .lineLimit(2)
                Text(
                    l10n(
                        AccessL10nKey.myOrderPricePerUnitFormat,
                        product.price.euroCurrencyText(locale: presentationLocale)
                    )
                )
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
            }
            quantityControls(
                product: product,
                quantity: quantity,
                isEditable: !viewModel.isReadOnlyMode,
                stacksWhenConstrained: true
            )
            .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }

    @ViewBuilder func checkoutDialog(_ alert: MyOrderCheckoutAlert) -> some View {
        switch alert {
        case .missingCommitments(let names):
            checkoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutMissingTitle),
                message: l10n(AccessL10nKey.myOrderCheckoutMissingMessage, names.formatted(.list(type: .and)))
            )
        case .exceededCommitments(let names):
            checkoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutExceededTitle),
                message: l10n(AccessL10nKey.myOrderCheckoutExceededMessage, names.formatted(.list(type: .and)))
            )
        case .incompatibleCommitments(let names):
            checkoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutIncompatibleTitle),
                message: l10n(AccessL10nKey.myOrderCheckoutIncompatibleMessage, names.formatted(.list(type: .and)))
            )
        case .ecoBasketPriceMismatch:
            checkoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutEcoPriceTitle),
                message: l10n(AccessL10nKey.myOrderCheckoutEcoPriceMessage)
            )
        case .ecocestaPriceChanged:
            ecocestaPriceChangedDialog(onDismiss: viewModel.dismissCheckoutAlert)
        case .orderWindowClosed:
            orderWindowClosedDialog(onDismiss: viewModel.dismissCheckoutAlert)
        case .submitFailed:
            checkoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutSubmitErrorTitle),
                message: l10n(AccessL10nKey.myOrderCheckoutSubmitErrorMessage)
            )
        case .readyToSubmit(let total, let noPickupEcoBaskets):
            reguertaDialog(
                type: .info,
                title: l10n(AccessL10nKey.myOrderCheckoutSuccessTitle),
                message: noPickupEcoBaskets > 0
                    ? l10n(
                        AccessL10nKey.myOrderCheckoutSuccessWithNoPickupMessage,
                        total.euroCurrencyText(locale: presentationLocale)
                    )
                    : l10n(
                        AccessL10nKey.myOrderCheckoutSuccessMessage,
                        total.euroCurrencyText(locale: presentationLocale)
                    ),
                primaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.commonAccept),
                    action: handleCheckoutSuccessAcknowledged
                ),
                dismissible: false
            )
        }
    }

    func checkoutErrorDialog(title: String, message: String) -> some View {
        reguertaDialog(
            type: .error,
            title: title,
            message: message,
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.commonAccept),
                action: viewModel.dismissCheckoutAlert
            ),
            onDismiss: viewModel.dismissCheckoutAlert
        )
    }

    func handleCheckoutSuccessAcknowledged() {
        viewModel.acknowledgeCheckoutSuccess()
        onCheckoutSuccessAcknowledge()
    }

    func stockLabel(for product: Product) -> (text: String, color: Color)? {
        guard product.stockMode == .finite else { return nil }
        let stock = max(0, product.stockQty ?? 0)
        guard stock > 0 else {
            return (l10n(AccessL10nKey.myOrderStockSoldOut), tokens.colors.feedbackError)
        }
        guard stock < 20 else { return nil }
        return (
            l10n(AccessL10nKey.myOrderStockRemainingFormat, stock.myOrderUiDecimal),
            stock < 10 ? tokens.colors.feedbackWarning : tokens.colors.actionPrimary
        )
    }

    private func ecoBasketNoPickupToggle(for product: Product) -> some View {
        Toggle(
            isOn: Binding(
                get: { viewModel.selectedEcoBasketOption(for: product) == ecoBasketOptionNoPickup },
                set: { cannotPickUp in
                    viewModel.selectEcoBasketOption(
                        productId: product.id,
                        option: cannotPickUp ? ecoBasketOptionNoPickup : ecoBasketOptionPickup
                    )
                }
            )
        ) {
            Text(LocalizedStringKey(AccessL10nKey.myOrderEcoBasketNoPickupToggle))
                .font(tokens.typography.labelRegular)
                .foregroundStyle(tokens.colors.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .tint(tokens.colors.controlAccent)
        .frame(minHeight: tokens.layout.minimumTouchTarget)
        .disabled(viewModel.isSubmittingCheckout)
        .accessibilityIdentifier("myOrder.ecoBasket.noPickup.\(product.id)")
    }

}

@MainActor
func orderWindowClosedDialog(onDismiss: @escaping () -> Void) -> some View {
    reguertaDialog(
        type: .info,
        title: l10n("my_order.checkout.order_window_closed"),
        message: l10n("my_order.checkout.order_window_closed_message"),
        primaryAction: ReguertaDialogAction(title: l10n(AccessL10nKey.commonAccept), action: onDismiss),
        onDismiss: onDismiss
    )
}

@MainActor
func ecocestaPriceChangedDialog(onDismiss: @escaping () -> Void) -> some View {
    reguertaDialog(
        type: .info,
        title: l10n("my_order.checkout.ecocesta_price_changed"),
        message: l10n("my_order.checkout.ecocesta_price_changed_message"),
        primaryAction: ReguertaDialogAction(title: l10n(AccessL10nKey.commonAccept), action: onDismiss),
        onDismiss: onDismiss
    )
}
