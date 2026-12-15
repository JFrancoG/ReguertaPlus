import SwiftUI

struct ReceivedOrdersSummaryContent: View {
    let tokens: ReguertaDesignTokens
    let snapshot: ReceivedOrdersSnapshot
    let selectedTab: ReceivedOrdersTab
    let updatingStatusOrderId: String?
    let showsStatusActions: Bool
    let onSelectStatus: (String, ProducerOrderStatus) -> Void

    @Environment(\.locale) private var locale
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @ScaledMetric(relativeTo: .body) private var productDescriptionIdealWidth: CGFloat = 120
    @ScaledMetric(relativeTo: .caption) private var productQuantityMaximumWidth: CGFloat = 72

    private var presentationLocale: Locale {
        reguertaPresentationLocale(fallback: locale)
    }

    var body: some View {
        switch selectedTab {
        case .byProduct:
            receivedOrdersList {
                ForEach(snapshot.byProductRows) { row in
                    productCard(row)
                }
            }

        case .byMember:
            receivedOrdersList {
                ForEach(snapshot.byMemberGroups) { group in
                    memberCard(
                        group,
                        onSelectStatus: { status in
                            onSelectStatus(group.orderId, status)
                        }
                    )
                }
            }
            .safeAreaInset(edge: .bottom, spacing: 0) {
                totalBar(total: snapshot.generalTotal)
            }
        }
    }
}

extension ReceivedOrdersSummaryContent {
    func receivedOrdersList<Content: View>(
        @ViewBuilder content: @escaping () -> Content
    ) -> some View {
        ScrollView(.vertical, showsIndicators: false) {
            LazyVStack(spacing: tokens.spacing.md) {
                content()
            }
            .frame(maxWidth: .infinity)
            .padding(.bottom, tokens.spacing.sm)
        }
    }

    var receivedOrdersProductNameFont: Font {
        tokens.typography.bodySecondary.weight(.bold)
    }

    var receivedOrdersSmallDetailFont: Font {
        tokens.typography.labelRegular
    }

    var receivedOrdersProductQuantityFont: Font {
        tokens.typography.titleSection
    }

    var receivedOrdersParentheticalFont: Font {
        tokens.typography.labelRegular
    }

    var receivedOrdersMemberAmountFont: Font {
        tokens.typography.body.weight(.bold)
    }

    var receivedOrdersMemberTotalFont: Font {
        tokens.typography.titleCard.weight(.bold)
    }

    var receivedOrdersGeneralTotalFont: Font {
        tokens.typography.titleDialog
    }

    @ViewBuilder func productCard(_ row: ReceivedOrdersProductRow) -> some View {
        reguertaListItemCard {
            Group {
                if dynamicTypeSize.isAccessibilitySize {
                    compactProductSummary(row)
                } else {
                    ViewThatFits(in: .horizontal) {
                        wideProductSummary(row)
                        compactProductSummary(row)
                    }
                }
            }
            .padding(.vertical, tokens.spacing.sm)
            .padding(.horizontal, tokens.spacing.sm)
        }
    }

    func wideProductSummary(_ row: ReceivedOrdersProductRow) -> some View {
        HStack(alignment: .center, spacing: tokens.spacing.xs) {
            receivedOrdersProductImage(urlString: row.productImageUrl)

            verticalDivider(height: OrderAdaptiveLayoutMetrics.compactProductImageSize)

            productDescription(row)
                .frame(idealWidth: productDescriptionIdealWidth, maxWidth: .infinity)

            verticalDivider(height: OrderAdaptiveLayoutMetrics.compactProductImageSize)

            productQuantity(row)
                .frame(maxWidth: productQuantityMaximumWidth)
                .fixedSize(horizontal: true, vertical: false)
        }
    }

    func compactProductSummary(_ row: ReceivedOrdersProductRow) -> some View {
        HStack(alignment: .center, spacing: tokens.spacing.md) {
            receivedOrdersProductImage(urlString: row.productImageUrl)
            VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                productDescription(row)
                    .frame(maxWidth: .infinity, alignment: .leading)
                productQuantity(row)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    func productDescription(_ row: ReceivedOrdersProductRow) -> some View {
        VStack(alignment: .center, spacing: tokens.spacing.xs) {
            Text(row.productName)
                .font(receivedOrdersProductNameFont)
                .foregroundStyle(tokens.colors.actionPrimary)
                .multilineTextAlignment(.center)
            Text(row.packagingLine)
                .font(receivedOrdersSmallDetailFont)
                .foregroundStyle(tokens.colors.textSecondary)
                .multilineTextAlignment(.center)
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    func productQuantity(_ row: ReceivedOrdersProductRow) -> some View {
        let unit = row.bulkQuantityKg != nil ? ProductMeasureOption.kilogram.abbreviation : row.quantityUnitLabel()
        return VStack(alignment: .center, spacing: tokens.spacing.xs) {
            Text((row.bulkQuantityKg ?? row.totalQuantity).myOrderUiDecimal(locale: presentationLocale))
                .font(receivedOrdersProductQuantityFont)
                .foregroundStyle(tokens.colors.textPrimary)
                .lineLimit(1)
                .minimumScaleFactor(0.78)
            Text(unit)
                .font(receivedOrdersSmallDetailFont)
                .foregroundStyle(tokens.colors.textSecondary)
                .multilineTextAlignment(.center)
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    @ViewBuilder
    func memberCard(
        _ group: ReceivedOrdersMemberGroup,
        onSelectStatus: @escaping (ProducerOrderStatus) -> Void
    ) -> some View {
        reguertaListItemCard {
            VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                HStack(alignment: .firstTextBaseline, spacing: tokens.spacing.sm) {
                    Text(group.consumerDisplayName)
                        .font(tokens.typography.body.weight(.semibold))
                        .foregroundStyle(tokens.colors.actionPrimary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .lineLimit(showsStatusActions && dynamicTypeSize.isAccessibilitySize ? nil : 1)
                        .minimumScaleFactor(0.78)

                    if !showsStatusActions {
                        producerStatusReadOnlyLabel(selectedStatus: group.producerStatus)
                    }
                }

                horizontalDivider()

                memberLinesSection(group)

                if showsStatusActions {
                    producerStatusControls(for: group, onSelectStatus: onSelectStatus)
                }
            }
            .padding(tokens.spacing.md)
        }
    }

    @ViewBuilder func memberLinesSection(_ group: ReceivedOrdersMemberGroup) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            ForEach(Array(group.lines.enumerated()), id: \.element.id) { _, line in
                memberLineRow(line)
                horizontalDivider(opacity: 0.6)
            }

            Text(
                l10n(
                    AccessL10nKey.receivedOrdersMemberTotalFormat,
                    group.total.euroCurrencyText(locale: presentationLocale)
                )
            )
                .font(receivedOrdersMemberTotalFont)
                .foregroundStyle(tokens.colors.feedbackError)
                .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }

    @ViewBuilder func memberLineRow(_ line: ReceivedOrdersMemberLine) -> some View {
        ViewThatFits(in: .horizontal) {
            wideMemberLineRow(line)
            compactMemberLineRow(line)
        }
    }

    func wideMemberLineRow(_ line: ReceivedOrdersMemberLine) -> some View {
        HStack(alignment: .center, spacing: tokens.spacing.sm) {
            memberProductDescription(line)
            .frame(maxWidth: .infinity, alignment: .leading)

            verticalDivider(height: OrderAdaptiveLayoutMetrics.compactDividerHeight)

            memberQuantityAndSubtotal(line)
            .frame(width: OrderAdaptiveLayoutMetrics.memberAmountColumnWidth)
        }
    }

    func compactMemberLineRow(_ line: ReceivedOrdersMemberLine) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            memberProductDescription(line)
            memberQuantityAndSubtotal(line)
                .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }

    func memberProductDescription(_ line: ReceivedOrdersMemberLine) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(line.productName)
                .font(tokens.typography.bodySecondary.weight(.semibold))
                .foregroundStyle(tokens.colors.textPrimary)
                .lineLimit(2)
            Text(line.packagingLine)
                .font(tokens.typography.labelRegular)
                .foregroundStyle(tokens.colors.textSecondary)
                .lineLimit(2)
            if line.skipsEcoBasketPickup {
                Text(LocalizedStringKey(AccessL10nKey.receivedOrdersMemberNoPickup))
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    func memberQuantityAndSubtotal(_ line: ReceivedOrdersMemberLine) -> some View {
        let unit = line.bulkQuantityKg != nil
            ? ProductMeasureOption.kilogram.abbreviation
            : "(\(line.quantityUnitLabel()))"
        return VStack(alignment: .center, spacing: tokens.spacing.xs) {
            HStack(alignment: .firstTextBaseline, spacing: tokens.spacing.xs) {
                Text((line.bulkQuantityKg ?? line.quantity).myOrderUiDecimal(locale: presentationLocale))
                    .font(receivedOrdersMemberAmountFont)
                    .foregroundStyle(tokens.colors.textPrimary)
                Text(unit)
                    .font(receivedOrdersParentheticalFont)
                    .foregroundStyle(tokens.colors.textSecondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            Text(line.subtotal.euroCurrencyText(locale: presentationLocale))
                .font(receivedOrdersMemberAmountFont)
                .foregroundStyle(tokens.colors.textPrimary)
        }
    }

    func producerStatusControls(
        for group: ReceivedOrdersMemberGroup,
        onSelectStatus: @escaping (ProducerOrderStatus) -> Void
    ) -> some View {
        let targets = group.producerStatus.preparationTargets
        let actions = ForEach(targets, id: \.self) { target in
            producerStatusAction(target, for: group.orderId, onSelectStatus: onSelectStatus)
        }

        return Group {
            if targets.count > 1 {
                VStack(spacing: tokens.spacing.xs) {
                    producerStatusLabel(selectedStatus: group.producerStatus)
                    if updatingStatusOrderId == group.orderId {
                        producerStatusSavingIndicator
                    } else {
                        adaptiveProducerStatusControls { actions }
                    }
                }
            } else {
                adaptiveProducerStatusControls {
                    producerStatusLabel(selectedStatus: group.producerStatus)
                    actions
                }
            }
        }
        .frame(maxWidth: .infinity)
    }

    @ViewBuilder
    func adaptiveProducerStatusControls<Content: View>(@ViewBuilder content: () -> Content) -> some View {
        if dynamicTypeSize.isAccessibilitySize {
            VStack(spacing: tokens.spacing.xs, content: content)
        } else {
            ViewThatFits(in: .horizontal) {
                HStack(spacing: tokens.spacing.sm, content: content)
                    .fixedSize(horizontal: true, vertical: false)
                VStack(spacing: tokens.spacing.xs, content: content)
            }
        }
    }

    var producerStatusSavingIndicator: some View {
        HStack(spacing: tokens.spacing.xs) {
            ProgressView()
                .tint(tokens.colors.actionPrimary)
                .accessibilityHidden(true)
            Text(LocalizedStringKey(AccessL10nKey.receivedOrdersStatusSaving))
                .multilineTextAlignment(.center)
        }
        .font(tokens.typography.labelRegular.weight(.semibold))
        .foregroundStyle(tokens.colors.textPrimary)
        .frame(minHeight: tokens.layout.minimumTouchTarget)
    }

    func producerStatusAction(
        _ targetStatus: ProducerOrderStatus,
        for orderId: String,
        onSelectStatus: @escaping (ProducerOrderStatus) -> Void
    ) -> some View {
        let isSaving = updatingStatusOrderId == orderId
        let isEnabled = updatingStatusOrderId == nil
        let actionTitle = switch targetStatus {
        case .unread, .read: AccessL10nKey.receivedOrdersReturnToReceived
        case .prepared: AccessL10nKey.receivedOrdersMarkPrepared
        case .delivered: AccessL10nKey.receivedOrdersMarkDelivered
        }
        let usesPrimaryColor = targetStatus != .read && isEnabled
        let shape = RoundedRectangle(
            cornerRadius: dynamicTypeSize.isAccessibilitySize ? tokens.radius.md : tokens.button.cornerRadius
        )
        let identifier = "receivedOrders.statusAction.\(orderId)"

        return Button {
            onSelectStatus(targetStatus)
        } label: {
            HStack(spacing: tokens.spacing.xs) {
                if isSaving {
                    ProgressView()
                        .tint(tokens.colors.actionPrimary)
                        .accessibilityHidden(true)
                }
                Text(LocalizedStringKey(isSaving ? AccessL10nKey.receivedOrdersStatusSaving : actionTitle))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .font(tokens.typography.labelRegular.weight(.semibold))
            .foregroundStyle(usesPrimaryColor ? tokens.colors.actionOnPrimary : tokens.colors.textPrimary)
            .padding(.horizontal, tokens.spacing.md)
            .padding(.vertical, tokens.spacing.sm)
            .background(shape.fill(usesPrimaryColor ? tokens.colors.actionPrimary : tokens.colors.surfacePrimary))
            .overlay(shape.strokeBorder(usesPrimaryColor ? .clear : tokens.colors.borderSubtle, lineWidth: 1))
            .opacity(isEnabled || isSaving ? 1 : 0.62)
            .frame(minWidth: tokens.layout.minimumTouchTarget, minHeight: tokens.layout.minimumTouchTarget)
            .contentShape(Rectangle())
        }
        .disabled(!isEnabled)
        .buttonStyle(ReguertaContrastPreservingButtonStyle())
        .accessibilityIdentifier(targetStatus == .delivered ? "\(identifier).delivered" : identifier)
    }

    func producerStatusReadOnlyLabel(selectedStatus: ProducerOrderStatus) -> some View {
        producerStatusText(selectedStatus)
            .font(tokens.typography.labelRegular.weight(.semibold))
            .foregroundStyle(tokens.colors.textSecondary)
            .lineLimit(1)
    }

    func producerStatusLabel(selectedStatus: ProducerOrderStatus) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: tokens.spacing.xs) {
            if selectedStatus == .prepared {
                Image(systemName: "checkmark")
                    .accessibilityHidden(true)
            }
            producerStatusText(selectedStatus)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .font(tokens.typography.labelRegular)
        .foregroundStyle(tokens.colors.textSecondary)
    }

    func producerStatusText(_ status: ProducerOrderStatus) -> Text {
        Text(l10n(AccessL10nKey.receivedOrdersStatusFormat, localizedReceivedOrderStatusTitle(status)))
    }

    func horizontalDivider(opacity: Double = 0.8) -> some View {
        Divider()
            .overlay(tokens.colors.borderSubtle.opacity(opacity))
    }

    func verticalDivider(height: CGFloat) -> some View {
        Rectangle()
            .fill(tokens.colors.borderSubtle.opacity(0.55))
            .frame(width: 1, height: height)
    }

    @ViewBuilder func totalBar(total: Double) -> some View {
        let shape = RoundedRectangle(cornerRadius: tokens.radius.sm, style: .continuous)

        HStack {
            Text(
                l10n(
                    AccessL10nKey.receivedOrdersGeneralTotalFormat,
                    total.euroCurrencyText(locale: presentationLocale)
                )
            )
                .font(receivedOrdersGeneralTotalFont)
                .foregroundStyle(tokens.colors.actionOnPrimary)
                .frame(maxWidth: .infinity, alignment: .center)
                .minimumScaleFactor(0.86)
        }
        .padding(.horizontal, tokens.spacing.md)
        .frame(minHeight: tokens.layout.minimumTouchTarget)
        .background(shape.fill(tokens.colors.actionPrimary))
        .overlay(
            shape.stroke(tokens.colors.borderSubtle.opacity(0.65), lineWidth: 1)
        )
        .clipShape(shape)
        .padding(.horizontal, tokens.spacing.sm)
        .padding(.bottom, tokens.spacing.sm)
        .allowsHitTesting(false)
    }

    @ViewBuilder func receivedOrdersProductImage(urlString: String?) -> some View {
        let imageSize = OrderAdaptiveLayoutMetrics.compactProductImageSize
        if let urlString, let url = URL(string: urlString), urlString.isNotEmpty {
            AsyncImage(url: url) { phase in
                switch phase {
                case .success(let image):
                    image.resizable().scaledToFill()
                default:
                    Image("product_no_available")
                        .resizable()
                        .scaledToFill()
                }
            }
            .frame(width: imageSize, height: imageSize)
            .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
        } else {
            Image("product_no_available")
                .resizable()
                .scaledToFill()
                .frame(width: imageSize, height: imageSize)
                .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
        }
    }
}
