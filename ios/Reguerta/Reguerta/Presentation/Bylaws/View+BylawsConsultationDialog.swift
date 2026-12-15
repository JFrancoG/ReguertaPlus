import SwiftUI

extension View {
    @MainActor
    func bylawsConsultationDialog(viewModel: BylawsFeatureViewModel, isActive: Bool) -> some View {
        let canPresent = isActive && viewModel.pdfPresentation == nil
        let showsPdfOpenFailure = canPresent && viewModel.showsPdfOpenFailure
        let messageKey = canPresent && viewModel.canAskQuestions ? viewModel.consultationMessageKey : nil
        let isPresented = showsPdfOpenFailure || messageKey != nil
        return allowsHitTesting(!isPresented)
            .disabled(isPresented)
            .accessibilityHidden(isPresented)
            .overlay {
                if showsPdfOpenFailure {
                    bylawsDialog(
                        type: .error,
                        titleKey: AccessL10nKey.bylawsPdfOpenFailedTitle,
                        messageKey: AccessL10nKey.bylawsPdfOpenFailedMessage,
                        dismiss: viewModel.dismissPdfOpenFailure
                    )
                } else if let messageKey {
                    let generationFailed = messageKey == AccessL10nKey.bylawsSummaryGenerationFailed
                    let titleKey = generationFailed
                        ? AccessL10nKey.bylawsGenerationFailedTitle
                        : AccessL10nKey.bylawsNoAnswerTitle
                    bylawsDialog(
                        type: generationFailed ? .error : .info,
                        titleKey: titleKey,
                        messageKey: generationFailed ? messageKey : AccessL10nKey.bylawsNoAnswerMessage,
                        dismiss: viewModel.dismissConsultationDialog
                    )
                }
            }
    }

    @MainActor
    private func bylawsDialog(
        type: ReguertaDialogType,
        titleKey: String,
        messageKey: String,
        dismiss: @escaping () -> Void
    ) -> some View {
        reguertaDialog(
            type: type,
            title: l10n(titleKey),
            message: l10n(messageKey),
            primaryAction: ReguertaDialogAction(title: AccessL10nKey.commonClose, action: dismiss),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, dismiss)
    }
}
