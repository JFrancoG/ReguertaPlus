import SwiftUI

enum ReguertaButtonVariant {
    case primary
    case secondary
    case destructive
    case archive
    case text
}

struct ReguertaButtonConfiguration {
    let title: LocalizedStringKey
    let variant: ReguertaButtonVariant
    let isEnabled: Bool
    let isLoading: Bool
    let fullWidth: Bool
    let fixedWidth: CGFloat?
    let horizontalContentPadding: CGFloat
    let cornerRadius: CGFloat?
    var disabledBackgroundColor: Color?
    let accessibilityIdentifier: String?
    let action: () -> Void

    var isInteractive: Bool {
        isEnabled && !isLoading
    }

    func backgroundColor(tokens: ReguertaDesignTokens) -> Color {
        let inactiveBackground = (!isEnabled ? disabledBackgroundColor : nil) ?? tokens.colors.surfaceSecondary
        return switch variant {
        case .primary:
            isInteractive ? tokens.colors.actionPrimary : inactiveBackground
        case .secondary:
            isInteractive ? tokens.colors.surfacePrimary : inactiveBackground
        case .destructive:
            isInteractive ? tokens.colors.feedbackError : inactiveBackground
        case .archive:
            isInteractive ? tokens.colors.archiveActionBackground : inactiveBackground
        case .text:
            .clear
        }
    }

    func foregroundColor(tokens: ReguertaDesignTokens) -> Color {
        if !isInteractive {
            return tokens.colors.textPrimary.opacity(0.86)
        }

        return switch variant {
        case .primary:
            tokens.colors.actionOnPrimary
        case .destructive:
            tokens.colors.feedbackOnError
        case .archive:
            tokens.colors.archiveActionForeground
        case .secondary:
            tokens.colors.textPrimary
        case .text:
            tokens.colors.actionPrimary
        }
    }

    func progressTint(tokens: ReguertaDesignTokens) -> Color {
        switch variant {
        case .primary, .destructive, .archive:
            foregroundColor(tokens: tokens)
        case .secondary, .text:
            tokens.colors.actionPrimary
        }
    }

    func fontStyle(tokens: ReguertaDesignTokens) -> Font {
        switch variant {
        case .primary, .destructive, .archive:
            tokens.button.primaryFont
        case .secondary:
            tokens.button.secondaryFont
        case .text:
            tokens.button.textFont
        }
    }
}

@MainActor
@ViewBuilder
func reguertaButton(
    _ title: LocalizedStringKey,
    variant: ReguertaButtonVariant = .primary,
    isEnabled: Bool = true,
    isLoading: Bool = false,
    fullWidth: Bool = true,
    fixedWidth: CGFloat? = nil,
    horizontalContentPadding: CGFloat = 0,
    cornerRadius: CGFloat? = nil,
    disabledBackgroundColor: Color? = nil,
    accessibilityIdentifier: String? = nil,
    action: @escaping () -> Void
) -> some View {
    ReguertaButtonView(
        configuration: ReguertaButtonConfiguration(
            title: title,
            variant: variant,
            isEnabled: isEnabled,
            isLoading: isLoading,
            fullWidth: fullWidth,
            fixedWidth: fixedWidth,
            horizontalContentPadding: horizontalContentPadding,
            cornerRadius: cornerRadius,
            disabledBackgroundColor: disabledBackgroundColor,
            accessibilityIdentifier: accessibilityIdentifier,
            action: action
        )
    )
}
