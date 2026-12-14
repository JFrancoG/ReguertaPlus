import SwiftUI

struct OrderLoadFailureCard: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    let message: LocalizedStringKey
    var detail: LocalizedStringKey?
    let retryTitle: LocalizedStringKey
    let onRetry: () -> Void

    var body: some View {
        if detail != nil, dynamicTypeSize.isAccessibilitySize {
            ScrollView {
                card
            }
            .scrollBounceBehavior(.basedOnSize)
        } else {
            card
        }
    }

    private var card: some View {
        reguertaCard {
            VStack(alignment: .leading, spacing: tokens.spacing.lg) {
                VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                    Text(message)
                    if let detail {
                        Text(detail)
                    }
                }
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
                retryButton
            }
        }
    }

    @ViewBuilder private var retryButton: some View {
        let button = reguertaButton(
            retryTitle,
            variant: .primary,
            horizontalContentPadding: tokens.spacing.sm,
            cornerRadius: dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
            action: onRetry
        )
        .multilineTextAlignment(.center)
        if dynamicTypeSize.isAccessibilitySize {
            button
        } else {
            button
                .containerRelativeFrame(.horizontal) { width, _ in width * 0.5 }
                .frame(maxWidth: .infinity)
        }
    }
}

#Preview("Error al cargar último pedido", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    ScrollView {
        OrderLoadFailureCard(
            message: LocalizedStringKey(AccessL10nKey.myOrderPreviousError),
            retryTitle: LocalizedStringKey(AccessL10nKey.myOrderPreviousRetry)
        ) {}
        .padding()
    }
}
