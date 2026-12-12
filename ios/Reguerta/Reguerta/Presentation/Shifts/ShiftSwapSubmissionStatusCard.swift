import SwiftUI

struct ShiftSwapSubmissionStatusCard: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    let status: ShiftSwapSubmissionStatus
    let canCheck: Bool
    let onCheck: () -> Void

    private var title: LocalizedStringKey {
        status == .found ? "shifts.swap_submission.found_title" : "coverage.uncertain_title"
    }

    private var message: LocalizedStringKey {
        switch status {
        case .unconfirmed, .checking: "shifts.swap_submission.hint"
        case .found: "shifts.swap_submission.found"
        case .notFound: "shifts.swap_submission.not_found"
        case .failed: "shifts.swap_submission.failed"
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(title)
                .font(tokens.typography.titleCard)
                .accessibilityAddTraits(.isHeader)
            Text(message)
                .font(tokens.typography.bodySecondary)
                .fixedSize(horizontal: false, vertical: true)
            reguertaButton(
                status == .checking ? "shifts.swap_submission.checking" : "shifts.swap_submission.check",
                isEnabled: canCheck,
                isLoading: status == .checking,
                fullWidth: false,
                horizontalContentPadding: tokens.spacing.sm,
                cornerRadius: dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
                accessibilityIdentifier: "shifts.swapSubmission.check",
                action: onCheck
            )
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
        }
        .foregroundStyle(tokens.colors.textPrimary)
        .padding(tokens.spacing.lg)
        .background(
            tokens.colors.surfaceSecondary,
            in: RoundedRectangle(cornerRadius: tokens.radius.md, style: .circular)
        )
    }
}

#Preview("Envío de cambio sin confirmar", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    ShiftSwapSubmissionStatusCard(status: .unconfirmed, canCheck: true, onCheck: {})
        .padding()
}
