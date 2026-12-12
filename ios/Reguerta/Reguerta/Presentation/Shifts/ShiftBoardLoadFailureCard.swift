import SwiftUI

struct ShiftBoardLoadFailureCard: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    let showsPreviouslyLoadedShifts: Bool
    var acknowledgedActionTitleKey: String?
    let onRetry: () -> Void

    var body: some View {
        let copy: (title: LocalizedStringKey, message: LocalizedStringKey?) = if let acknowledgedActionTitleKey {
            (LocalizedStringKey(acknowledgedActionTitleKey), "coverage.admin_spacing_refresh_failure")
        } else if showsPreviouslyLoadedShifts {
            ("shifts.board_refresh_failure", "shifts.board_previously_loaded")
        } else {
            ("shifts.board_load_failure", nil)
        }
        VStack(alignment: .leading, spacing: tokens.spacing.xxl) {
            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                Text(copy.title)
                    .font(tokens.typography.titleCard)
                    .foregroundStyle(tokens.colors.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                if let message = copy.message {
                    Text(message)
                        .font(tokens.typography.bodySecondary)
                        .foregroundStyle(tokens.colors.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            reguertaButton(
                "coverage.retry",
                horizontalContentPadding: tokens.spacing.sm,
                cornerRadius: dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
                accessibilityIdentifier: "shifts.retryBoard",
                action: onRetry
            )
            .multilineTextAlignment(.center)
            .containerRelativeFrame(.horizontal) { width, _ in
                dynamicTypeSize.isAccessibilitySize ? max(0, width - 2 * tokens.spacing.lg) : width * 0.5
            }
            .frame(maxWidth: .infinity)
        }
        .padding(tokens.spacing.lg)
        .background(
            tokens.colors.surfaceSecondary,
            in: RoundedRectangle(cornerRadius: tokens.radius.md, style: .circular)
        )
    }
}

#Preview("Error del tablón", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    ScrollView {
        ShiftBoardLoadFailureCard(showsPreviouslyLoadedShifts: false, onRetry: {})
            .padding()
    }
}
