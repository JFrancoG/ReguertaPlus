import SwiftUI

extension MyOrderRouteView {
    var commonPurchaseBadge: some View {
        Text(LocalizedStringKey(AccessL10nKey.myOrderBadgeCommonPurchase))
            .font(.custom("CabinSketch-Bold", size: 12, relativeTo: .footnote))
            .foregroundStyle(tokens.colors.actionPrimary)
            .padding(.horizontal, tokens.spacing.sm)
            .padding(.vertical, tokens.spacing.xs)
            .background(tokens.colors.actionPrimary.opacity(0.12))
            .clipShape(Capsule())
    }
}
