import SwiftUI

enum NewsFeedbackDialog: Equatable {
    case confirmation(NewsSaveConfirmation)
    case failure(UInt64)
    case imageUploadFailure(UInt64)
    case loadFailure(UInt64)
    case deletion(UInt64, outcome: NewsDeletionFeedback.Outcome)
    case publication(UUID, outcome: NewsPublicationFeedback.Outcome)
}

private struct NewsFeedbackDialogPresentation {
    let type: ReguertaDialogType
    let title: String
    let message: String
}

private extension NewsFeedbackDialog {
    var presentation: NewsFeedbackDialogPresentation {
        switch self {
        case .confirmation(let confirmation):
            let title = confirmation.isNew
                ? AccessL10nKey.newsSaveCreatedDialogTitle
                : AccessL10nKey.newsSaveUpdatedDialogTitle
            let message = confirmation.isNew
                ? AccessL10nKey.newsSaveCreatedDialogMessage
                : AccessL10nKey.newsSaveUpdatedDialogMessage
            return NewsFeedbackDialogPresentation(type: .info, title: title, message: message)
        case .failure:
            return NewsFeedbackDialogPresentation(
                type: .error,
                title: AccessL10nKey.newsSaveFailureDialogTitle,
                message: AccessL10nKey.feedbackUnableSaveChanges
            )
        case .imageUploadFailure:
            return NewsFeedbackDialogPresentation(
                type: .error,
                title: AccessL10nKey.newsImageUploadFailureTitle,
                message: AccessL10nKey.newsPublicationFailureMessage
            )
        case .loadFailure:
            return NewsFeedbackDialogPresentation(
                type: .error,
                title: AccessL10nKey.feedbackLoadFailureTitle,
                message: AccessL10nKey.feedbackUnableLoadData
            )
        case .deletion(_, outcome: .deleted):
            return NewsFeedbackDialogPresentation(
                type: .info,
                title: AccessL10nKey.feedbackNewsDeleted,
                message: AccessL10nKey.newsDeleteSuccessMessage
            )
        case .deletion(_, outcome: .failed):
            return NewsFeedbackDialogPresentation(
                type: .error,
                title: AccessL10nKey.newsDeleteFailureTitle,
                message: AccessL10nKey.newsPublicationFailureMessage
            )
        case .publication(_, outcome: .archived):
            return NewsFeedbackDialogPresentation(
                type: .info,
                title: AccessL10nKey.feedbackNewsArchived,
                message: AccessL10nKey.newsArchiveSuccessMessage
            )
        case .publication(_, outcome: .archiveFailed):
            return NewsFeedbackDialogPresentation(
                type: .error,
                title: AccessL10nKey.newsArchiveFailureTitle,
                message: AccessL10nKey.newsPublicationFailureMessage
            )
        case .publication(_, outcome: .restored):
            return NewsFeedbackDialogPresentation(
                type: .info,
                title: AccessL10nKey.feedbackNewsRestored,
                message: AccessL10nKey.newsRestoreSuccessMessage
            )
        case .publication(_, outcome: .restorationFailed):
            return NewsFeedbackDialogPresentation(
                type: .error,
                title: AccessL10nKey.newsRestoreFailureTitle,
                message: AccessL10nKey.newsPublicationFailureMessage
            )
        }
    }
}

extension NewsNotificationsFeatureViewModel {
    var newsSaveDialog: NewsFeedbackDialog? {
        if let pendingNewsSaveFailureID {
            return .failure(pendingNewsSaveFailureID)
        }
        return pendingNewsSaveConfirmation.map(NewsFeedbackDialog.confirmation)
    }

    var newsLoadDialog: NewsFeedbackDialog? {
        pendingNewsLoadFailureID.map(NewsFeedbackDialog.loadFailure)
    }

    var newsImageUploadFailureDialog: NewsFeedbackDialog? {
        guard let failure = pendingNewsImageUploadFailure, failure.routeRevision == newsFeedbackRouteRevision,
              isCurrentSession(failure.context) else { return nil }
        return .imageUploadFailure(failure.operationId)
    }

    func dismissNewsImageUploadFailure(id: UInt64) {
        guard pendingNewsImageUploadFailure?.operationId == id else { return }
        pendingNewsImageUploadFailure = nil
    }

    func newsDeletionFeedbackDialog(fromEditor: Bool) -> NewsFeedbackDialog? {
        guard let feedback = pendingNewsDeletionFeedback, isCurrentSession(feedback.request.context) else { return nil }
        let request = feedback.request
        if feedback.outcome == .failed {
            guard request.routeRevision == newsFeedbackRouteRevision, (request.editor != nil) == fromEditor,
                  request.editor.map(ownsNewsEditor) ?? true else { return nil }
        } else if fromEditor {
            return nil
        }
        return .deletion(request.revision, outcome: feedback.outcome)
    }

    func dismissNewsDeletionFeedback(revision: UInt64, outcome: NewsDeletionFeedback.Outcome) {
        guard let feedback = pendingNewsDeletionFeedback, feedback.request.revision == revision,
              feedback.outcome == outcome else { return }
        pendingNewsDeletionFeedback = nil
    }

    func newsPublicationFeedbackDialog(fromEditor: Bool) -> NewsFeedbackDialog? {
        guard let feedback = pendingNewsPublicationFeedback, (feedback.change.editor != nil) == fromEditor,
              ownsNewsPublicationFeedback(feedback.change) else { return nil }
        return .publication(feedback.change.id, outcome: feedback.outcome)
    }
}

extension View {
    @MainActor
    func newsFeedbackDialog(
        _ dialog: NewsFeedbackDialog?,
        onClose: @escaping (NewsFeedbackDialog) -> Void
    ) -> some View {
        return allowsHitTesting(dialog == nil)
            .disabled(dialog != nil)
            .accessibilityHidden(dialog != nil)
            .overlay {
                if let dialog {
                    let presentation = dialog.presentation
                    reguertaDialog(
                        type: presentation.type,
                        title: l10n(presentation.title),
                        message: l10n(presentation.message),
                        primaryAction: ReguertaDialogAction(title: AccessL10nKey.commonActionClose) {
                            onClose(dialog)
                        }
                    )
                }
            }
    }
}
