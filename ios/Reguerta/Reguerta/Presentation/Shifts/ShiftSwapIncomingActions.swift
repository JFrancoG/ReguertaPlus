import SwiftUI

struct ShiftSwapIncomingActions: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @ScaledMetric(relativeTo: .body) private var compactButtonWidth: CGFloat = 96
    @ScaledMetric(relativeTo: .body) private var maximumButtonWidth: CGFloat = 140

    let canRespond: Bool
    let sendingResponse: ShiftSwapResponseStatus?
    let acceptTitle: String
    let rejectTitle: String
    let onAccept: () -> Void
    let onReject: () -> Void

    var body: some View {
        Group {
            if dynamicTypeSize.isAccessibilitySize {
                stackedActions
            } else {
                ViewThatFits(in: .horizontal) {
                    pairedActions
                    stackedActions
                }
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
    }

    private var pairedActions: some View {
        let spacing = tokens.spacing.sm
        return HStack(spacing: spacing) {
            buttons(padding: tokens.spacing.xs)
        }
        .frame(minWidth: 2 * compactButtonWidth + spacing, maxWidth: 2 * maximumButtonWidth + spacing)
    }

    private var stackedActions: some View {
        VStack(spacing: tokens.spacing.sm) {
            buttons(padding: tokens.spacing.sm)
        }
    }

    @ViewBuilder
    private func buttons(padding: CGFloat) -> some View {
        responseButton(.available, padding: padding)
        responseButton(.unavailable, padding: padding)
    }

    private func responseButton(_ response: ShiftSwapResponseStatus, padding: CGFloat) -> some View {
        let isAvailable = response == .available
        let isSending = sendingResponse == response
        let title = isAvailable ? acceptTitle : rejectTitle
        let titleKey = isSending ? AccessL10nKey.shiftSwapRequestActionSendingResponseShort : title
        let accessibilityLabel = isSending ? l10n(AccessL10nKey.shiftSwapRequestActionSendingResponse) : title
        return reguertaButton(
            LocalizedStringKey(titleKey),
            variant: isAvailable ? .primary : .secondary,
            isEnabled: canRespond,
            horizontalContentPadding: padding,
            cornerRadius: isSending && dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
            disabledBackgroundColor: tokens.colors.disabledActionBackground,
            action: isAvailable ? onAccept : onReject
        )
        .accessibilityLabel(Text(accessibilityLabel))
    }
}

#Preview("Responder a una solicitud", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    ShiftSwapIncomingActions(
        canRespond: true,
        sendingResponse: nil,
        acceptTitle: l10n(AccessL10nKey.shiftSwapRequestActionAcceptShort),
        rejectTitle: l10n(AccessL10nKey.shiftSwapRequestActionRejectShort)
    ) {} onReject: {}
    .frame(width: 204)
    .padding()
}
