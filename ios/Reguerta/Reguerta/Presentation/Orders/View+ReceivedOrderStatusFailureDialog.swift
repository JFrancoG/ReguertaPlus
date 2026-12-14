import SwiftUI

extension View {
    @MainActor
    func receivedOrderStatusFailureDialog(viewModel: ReceivedOrdersRouteViewModel, isActive: Bool) -> some View {
        let feedback = isActive ? viewModel.statusWriteFeedback : nil
        return allowsHitTesting(feedback == nil)
            .disabled(feedback != nil)
            .accessibilityHidden(feedback != nil)
            .overlay {
                if let feedback {
                    let failedAction = switch feedback.attemptedStatus {
                    case .unread, .read: AccessL10nKey.receivedOrdersStatusMarkReceivedFailure
                    case .prepared: AccessL10nKey.receivedOrdersStatusMarkPreparedFailure
                    case .delivered: AccessL10nKey.receivedOrdersStatusMarkDeliveredFailure
                    }
                    let explanation = feedback.result == .permissionDenied
                        ? AccessL10nKey.receivedOrdersStatusPermissionDenied
                        : AccessL10nKey.receivedOrdersStatusFailure
                    reguertaDialog(
                        type: .error,
                        title: l10n(AccessL10nKey.receivedOrdersStatusSaveError),
                        message: "\(l10n(failedAction)) \(l10n(explanation))",
                        primaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.commonAccept),
                            accessibilityIdentifier: "receivedOrders.statusFailure.accept"
                        ) {
                            viewModel.dismissStatusWriteFeedback(id: feedback.id)
                        },
                        keepsContentInsideSafeArea: true
                    )
                    .id(feedback.id)
                }
            }
    }
}
