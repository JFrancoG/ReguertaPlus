import SwiftUI

enum UsersFeedbackDialog: Equatable {
    case loadFailure(UInt64)
    case duplicateEmail(UUID)
    case saveFailure(UInt64)

    var titleKey: String {
        switch self {
        case .loadFailure: AccessL10nKey.feedbackLoadFailureTitle
        case .duplicateEmail: AccessL10nKey.authErrorEmailAlreadyInUse
        case .saveFailure: AccessL10nKey.usersSaveFailureDialogTitle
        }
    }

    var messageKey: String {
        switch self {
        case .loadFailure: AccessL10nKey.feedbackUnableLoadData
        case .duplicateEmail: AccessL10nKey.usersEditorDuplicateEmailDialogBody
        case .saveFailure: AccessL10nKey.feedbackUnableSaveChanges
        }
    }
}

extension View {
    @MainActor
    func usersFeedbackDialog(
        _ dialog: UsersFeedbackDialog?,
        onClose: @escaping (UsersFeedbackDialog) -> Void
    ) -> some View {
        allowsHitTesting(dialog == nil)
            .disabled(dialog != nil)
            .accessibilityHidden(dialog != nil)
            .overlay {
                if let dialog {
                    reguertaDialog(
                        type: .error,
                        title: l10n(dialog.titleKey),
                        message: l10n(dialog.messageKey),
                        primaryAction: ReguertaDialogAction(title: AccessL10nKey.commonActionClose) {
                            onClose(dialog)
                        }
                    )
                }
            }
    }
}
