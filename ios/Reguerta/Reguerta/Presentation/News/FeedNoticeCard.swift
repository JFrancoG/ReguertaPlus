import SwiftUI

@MainActor
func feedNoticeCard<Accessory: View>(
    _ message: LocalizedStringKey,
    tokens: ReguertaDesignTokens,
    @ViewBuilder accessory: () -> Accessory = { EmptyView() }
) -> some View {
    VStack(alignment: .leading, spacing: tokens.spacing.lg) {
        Text(message)
            .font(tokens.typography.body)
            .foregroundStyle(tokens.colors.textPrimary)
            .fixedSize(horizontal: false, vertical: true)
        accessory()
    }
    .padding(tokens.spacing.lg)
    .frame(maxWidth: .infinity, alignment: .leading)
    .background(tokens.colors.surfaceSecondary, in: RoundedRectangle(cornerRadius: tokens.radius.md, style: .circular))
}
