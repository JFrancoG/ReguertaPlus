import SwiftUI

extension View {
    @MainActor
    func usersAccessConfirmation(
        viewModel: UsersFeatureViewModel,
        isActive: @escaping @MainActor () -> Bool
    ) -> some View {
        let isAvailable = { isActive() && viewModel.canManageMembers && !viewModel.isEditorOpen }
        let member = isAvailable() ? viewModel.pendingToggleMember : nil
        return allowsHitTesting(member == nil)
            .disabled(member != nil)
            .accessibilityHidden(member != nil)
            .overlay {
                if let member {
                    let sessionGeneration = viewModel.sessionIdentityEpoch
                    let cancel = viewModel.dismissToggleActive
                    let title = member.isActive
                        ? AccessL10nKey.usersToggleActiveAlertTitleDeactivate
                        : AccessL10nKey.usersToggleActiveAlertTitleActivate
                    let message = member.isActive
                        ? AccessL10nKey.usersToggleActiveAlertMessageDeactivate
                        : AccessL10nKey.usersToggleActiveAlertMessageActivate
                    reguertaDialog(
                        type: member.isActive ? .error : .info,
                        title: l10n(title),
                        message: l10n(message, member.displayName),
                        primaryAction: ReguertaDialogAction(title: AccessL10nKey.commonAccept) {
                            Task {
                                guard isAvailable(), viewModel.sessionIdentityEpoch == sessionGeneration,
                                      let pending = viewModel.pendingToggleMember, pending.id == member.id,
                                      pending.isActive == member.isActive else { return }
                                _ = await viewModel.confirmToggleActive()
                            }
                        },
                        secondaryAction: ReguertaDialogAction(title: AccessL10nKey.commonActionCancel, action: cancel),
                        keepsContentInsideSafeArea: true,
                        onDismiss: cancel
                    )
                    .accessibilityAction(.escape, cancel)
                }
            }
    }
}
