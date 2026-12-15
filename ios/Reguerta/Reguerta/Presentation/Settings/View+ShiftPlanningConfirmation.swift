import SwiftUI

extension View {
    @MainActor
    func shiftPlanningConfirmation(
        shifts: ShiftsFeatureViewModel,
        currentSession: @escaping @MainActor () -> AuthorizedSession?
    ) -> some View {
        func visibleRequest() -> ShiftPlanningRequest? {
            shifts.visibleShiftPlanningConfirmation(for: currentSession())
        }

        let pendingRequest = visibleRequest()
        return allowsHitTesting(pendingRequest == nil)
            .disabled(pendingRequest != nil)
            .accessibilityHidden(pendingRequest != nil)
            .overlay {
                if let pendingRequest {
                    let (titleKey, messageKey) = switch pendingRequest.intent {
                    case .preview:
                        (
                            AccessL10nKey.settingsShiftPlanningAlertTitlePreview,
                            AccessL10nKey.settingsShiftPlanningAlertMessage
                        )
                    case .stage:
                        (
                            AccessL10nKey.settingsShiftPlanningAlertTitleStage,
                            AccessL10nKey.settingsShiftPlanningAlertMessageStage
                        )
                    }
                    let cancel = {
                        guard visibleRequest()?.id == pendingRequest.id else { return }
                        shifts.dismissShiftPlanningRequest()
                    }
                    reguertaDialog(
                        type: .info,
                        title: l10n(titleKey),
                        message: l10n(messageKey),
                        primaryAction: ReguertaDialogAction(title: l10n(AccessL10nKey.commonActionConfirm)) {
                            Task {
                                guard visibleRequest()?.id == pendingRequest.id else { return }
                                await shifts.confirmShiftPlanningRequest()
                            }
                        },
                        secondaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.commonActionCancel),
                            action: cancel
                        ),
                        keepsSecondaryActionFirst: true,
                        keepsContentInsideSafeArea: true
                    )
                    .accessibilityAction(.escape, cancel)
                }
            }
    }
}

extension ShiftsFeatureViewModel {
    func visibleShiftPlanningConfirmation(for session: AuthorizedSession?) -> ShiftPlanningRequest? {
        guard let member = session?.member, member.isAdmin,
              let request = pendingShiftPlanningRequest, request.requestedByUserId == member.id,
              !isSubmittingShiftPlanningRequest,
              !isShiftPlanningConfirmationBlocked else { return nil }
        return request
    }
}
