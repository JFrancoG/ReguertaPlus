import SwiftUI

struct NotificationAudiencePicker: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var showsOptions = false

    let tokens: ReguertaDesignTokens
    @Binding var selection: NotificationAudience

    var body: some View {
        let label = LocalizedStringKey(AccessL10nKey.notificationsFieldAudience)
        let value = LocalizedStringKey(selection.titleKey)

        VStack(alignment: .leading, spacing: tokens.spacing.md) {
            Text(label)
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
                .accessibilityHidden(true)

            Button {
                showsOptions = true
            } label: {
                HStack(spacing: tokens.spacing.xs) {
                    Text(value)
                        .font(tokens.typography.body)
                        .multilineTextAlignment(.leading)
                    Image(systemName: "chevron.up.chevron.down")
                        .font(.footnote.weight(.semibold))
                        .accessibilityHidden(true)
                }
                .foregroundStyle(tokens.colors.actionPrimary)
                .padding(.horizontal, tokens.spacing.sm)
                .frame(minHeight: tokens.layout.minimumTouchTarget)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(label))
            .accessibilityValue(Text(value))
            .accessibilityIdentifier("notification.editor.audience")
            .popover(isPresented: $showsOptions) {
                ViewThatFits(in: .vertical) {
                    rows
                    ScrollView { rows }
                }
                .frame(idealWidth: dynamicTypeSize.isAccessibilitySize ? 360 : 240)
                .presentationCompactAdaptation(.popover)
                .presentationBackground(tokens.colors.surfacePrimary)
                .accessibilityAction(.escape) { showsOptions = false }
            }
        }
    }

    private var rows: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(NotificationAudience.allCases, id: \.self) { audience in
                let isSelected = selection == audience
                Button {
                    selection = audience
                    showsOptions = false
                } label: {
                    HStack(spacing: tokens.spacing.sm) {
                        Image(systemName: "checkmark")
                            .font(.footnote.weight(.semibold))
                            .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
                            .foregroundStyle(tokens.colors.actionPrimary)
                            .opacity(isSelected ? 1 : 0)
                            .accessibilityHidden(true)
                        Text(LocalizedStringKey(audience.titleKey))
                            .font(tokens.typography.body)
                            .foregroundStyle(tokens.colors.textPrimary)
                            .fixedSize(horizontal: false, vertical: true)
                            .multilineTextAlignment(.leading)
                    }
                    .padding(.horizontal, tokens.spacing.lg)
                    .frame(maxWidth: .infinity, minHeight: tokens.layout.minimumTouchTarget, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
        .padding(.vertical, tokens.spacing.sm)
    }
}
