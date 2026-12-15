import SwiftUI

struct BylawsQuestionSectionView: View {
    @FocusState private var isQuestionFocused: Bool

    let tokens: ReguertaDesignTokens
    @Binding var query: String
    let canAskQuestions: Bool
    let isLoading: Bool
    let isSendEnabled: Bool
    let onSend: () -> Void
    let onOpenPdf: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.lg) {
            Text(LocalizedStringKey(AccessL10nKey.bylawsSubtitle))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)

            reguertaButton(
                LocalizedStringKey(AccessL10nKey.bylawsOpenPdfAction),
                fullWidth: false,
                horizontalContentPadding: tokens.spacing.lg
            ) {
                isQuestionFocused = false
                onOpenPdf()
            }
            .frame(maxWidth: .infinity)

            if canAskQuestions {
                questionForm
            } else {
                Text(LocalizedStringKey(AccessL10nKey.bylawsPdfOnlyMessage))
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textSecondary)
                    .padding(tokens.spacing.md)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(tokens.colors.surfaceSecondary.opacity(0.35))
                    .compositingGroup()
                    .clipShape(RoundedRectangle(cornerRadius: tokens.radius.md))
            }
        }
    }

    private var questionForm: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.md) {
            Text(LocalizedStringKey(AccessL10nKey.bylawsQuestionHeading))
                .font(tokens.typography.titleCard)
                .foregroundStyle(tokens.colors.textPrimary)
                .accessibilityAddTraits(.isHeader)

            Text(LocalizedStringKey(AccessL10nKey.bylawsQuestionLanguageNote))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)

            BylawsQuestionComposerView(
                tokens: tokens,
                query: $query,
                isQuestionFocused: $isQuestionFocused,
                isLoading: isLoading,
                isSendEnabled: isSendEnabled,
                onSend: onSend
            )
        }
    }
}

#Preview("Consulta", traits: .modifier(BylawsPreviewModifier())) {
    @Previewable @State var query = "¿Qué ocurre si dimite la coordinación general?"

    BylawsQuestionSectionView(
        tokens: .light,
        query: $query,
        canAskQuestions: true,
        isLoading: false,
        isSendEnabled: true
    ) {
    } onOpenPdf: {
    }
    .padding()
}
