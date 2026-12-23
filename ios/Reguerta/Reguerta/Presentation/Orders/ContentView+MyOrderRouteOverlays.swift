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

    func cartOverlay(bottomInset: CGFloat) -> some View {
        ZStack(alignment: .bottom) {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                cartOverlayHeader
                cartOverlayProductsList(bottomInset: bottomInset)
            }
            .padding(.top, 0)
            .padding(.horizontal, tokens.spacing.lg)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)

            cartOverlayCheckoutFooter
                .padding(.bottom, tokens.spacing.md + bottomInset)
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

    func cartOverlayProductsList(bottomInset: CGFloat) -> some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: tokens.spacing.sm) {
                ForEach(viewModel.selectedProducts) { product in
                    selectedProductCard(product)
                }
            }
            .padding(.bottom, tokens.layout.minimumTouchTarget + tokens.spacing.xxl + tokens.spacing.xl + bottomInset)
        }
        .ignoresSafeArea(.container, edges: .bottom)
    }

    @ViewBuilder
    var cartOverlayCheckoutFooter: some View {
        if !viewModel.isReadOnlyConfirmedView {
            ReguertaFloatingActionButtonView(
                title: Text(verbatim: viewModel.finalizeCheckoutTitle),
                isEnabled: viewModel.canSubmitCheckout,
                accessibilityIdentifier: "myOrder.checkoutButton",
                shadowRadius: 4,
                shadowVerticalOffset: 1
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
        let selectedOption = viewModel.selectedEcoBasketOption(for: product)

        reguertaListItemCard {
            VStack(alignment: .leading, spacing: 0) {
                Spacer().frame(height: tokens.spacing.lg)
                HStack(alignment: .top, spacing: tokens.spacing.sm) {
                    productImage(product)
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
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, tokens.spacing.md)

                Spacer().frame(height: tokens.spacing.md)

                quantityControls(
                    product: product,
                    quantity: quantity,
                    isEditable: !viewModel.isReadOnlyMode
                )
                .frame(maxWidth: .infinity, alignment: .trailing)
                .padding(.horizontal, tokens.spacing.md)

                if product.isEcoBasket, quantity > 0, !viewModel.isReadOnlyMode {
                    Spacer().frame(height: tokens.spacing.md)
                    ecoBasketOptionSelector(
                        selectedOption: selectedOption,
                        onOptionSelected: { option in
                            viewModel.selectEcoBasketOption(productId: product.id, option: option)
                        }
                    )
                    .padding(.horizontal, tokens.spacing.md)
                }
                Spacer().frame(height: tokens.spacing.lg)
            }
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

    @ViewBuilder
    func ecoBasketOptionSelector(
        selectedOption: String,
        onOptionSelected: @escaping (String) -> Void
    ) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(LocalizedStringKey(AccessL10nKey.myOrderEcoBasketOptionLabel))
                .font(tokens.typography.label.weight(.semibold))
                .foregroundStyle(tokens.colors.textPrimary)

            HStack(spacing: tokens.spacing.sm) {
                ecoBasketOptionButton(
                    title: LocalizedStringKey(AccessL10nKey.myOrderEcoBasketOptionPickup),
                    isSelected: selectedOption == ecoBasketOptionPickup,
                    onTap: { onOptionSelected(ecoBasketOptionPickup) }
                )
                ecoBasketOptionButton(
                    title: LocalizedStringKey(AccessL10nKey.myOrderEcoBasketOptionNoPickup),
                    isSelected: selectedOption == ecoBasketOptionNoPickup,
                    onTap: { onOptionSelected(ecoBasketOptionNoPickup) }
                )
            }
        }
    }

    @ViewBuilder
    func ecoBasketOptionButton(
        title: LocalizedStringKey,
        isSelected: Bool,
        onTap: @escaping () -> Void
    ) -> some View {
        Button(action: onTap) {
            HStack(spacing: tokens.spacing.xs) {
                if isSelected {
                    Image(systemName: "checkmark.circle.fill")
                        .accessibilityHidden(true)
                }
                Text(title)
            }
                .font(tokens.typography.bodySecondary.weight(.semibold))
                .foregroundStyle(isSelected ? tokens.colors.actionPrimary : tokens.colors.textSecondary)
                .frame(maxWidth: .infinity)
                .frame(minHeight: tokens.layout.minimumTouchTarget)
                .padding(.vertical, tokens.spacing.xs)
                .background(
                    RoundedRectangle(cornerRadius: tokens.radius.sm)
                        .fill(
                            isSelected
                                ? tokens.colors.actionPrimary.opacity(0.14)
                                : tokens.colors.surfacePrimary
                        )
                )
                .overlay(
                    RoundedRectangle(cornerRadius: tokens.radius.sm)
                        .stroke(
                            isSelected
                                ? tokens.colors.actionPrimary
                                : tokens.colors.borderSubtle,
                            lineWidth: 1
                        )
                )
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }

}

/// Replace the draft and all checkout actions only after a verified out-of-stock verdict.
struct RejectedCartView: View {
    let productName: String

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "cart.badge.minus")
                .font(.largeTitle)
                .accessibilityHidden(true)
            Text("Compra rechazada").font(.title.bold())
            Text("Se han agotado las existencias de \(productName).")
            Text("No se ha reservado ningún producto.")
            Divider()
            Text("A pagar · 0,00 €").font(.title2.bold())
        }
        .multilineTextAlignment(.center)
        .foregroundStyle(.primary)
        .padding(24)
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("myOrder.rejected")
    }
}
