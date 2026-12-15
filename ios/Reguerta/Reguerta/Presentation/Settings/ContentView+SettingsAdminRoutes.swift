import SwiftUI
import UIKit

struct AdminToolsCardView: View {
    let tokens: ReguertaDesignTokens
    let viewModel: UsersFeatureViewModel
    @Binding var isExpanded: Bool

    var body: some View {
        reguertaCard {
            DisclosureGroup(isExpanded: $isExpanded) {
                VStack(alignment: .leading, spacing: tokens.spacing.md) {
                    ForEach(viewModel.sortedMembers) { member in
                        AdminMemberRowView(
                            tokens: tokens,
                            member: member,
                            onToggleAdmin: { memberId in
                                Task { _ = await viewModel.toggleAdmin(memberId: memberId) }
                            },
                            onToggleActive: { memberId in
                                Task { _ = await viewModel.toggleActive(memberId: memberId) }
                            }
                        )
                    }

                    Divider()

                    Text(localizedKey(AccessL10nKey.adminCreatePreAuthorizedTitle))
                        .font(tokens.typography.titleCard)
                    TextField(localizedKey(AccessL10nKey.displayNameLabel), text: draftStringBinding(\.displayName))
                        .textFieldStyle(.roundedBorder)
                    TextField(localizedKey(AccessL10nKey.emailLabel), text: draftStringBinding(\.email))
                        .textInputAutocapitalization(.never)
                        .textFieldStyle(.roundedBorder)

                    Toggle(localizedKey(AccessL10nKey.roleMember), isOn: draftBoolBinding(\.isMember))
                        .tint(tokens.colors.controlAccent)
                    Toggle(localizedKey(AccessL10nKey.roleProducer), isOn: draftBoolBinding(\.isProducer))
                        .tint(tokens.colors.controlAccent)
                    Toggle(localizedKey(AccessL10nKey.roleAdmin), isOn: draftBoolBinding(\.isAdmin))
                        .tint(tokens.colors.controlAccent)
                    Toggle(localizedKey(AccessL10nKey.roleActive), isOn: draftBoolBinding(\.isActive))
                        .tint(tokens.colors.controlAccent)

                    Button {
                        Task { _ = await viewModel.createAuthorizedMember() }
                    } label: {
                        Text(localizedKey(AccessL10nKey.createMember))
                    }
                    .disabled(viewModel.isSavingMember)
                }
                .padding(.top, tokens.spacing.sm)
            } label: {
                VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                    Text(localizedKey(AccessL10nKey.adminManageMembersTitle))
                        .font(tokens.typography.titleCard)
                    Text(localizedKey(AccessL10nKey.adminManageMembersSubtitle))
                        .font(tokens.typography.bodySecondary)
                        .foregroundStyle(tokens.colors.textSecondary)
                }
            }
        }
    }

    private func draftStringBinding(_ keyPath: WritableKeyPath<MemberDraft, String>) -> Binding<String> {
        Binding(
            get: { viewModel.draft[keyPath: keyPath] },
            set: {
                var updated = viewModel.draft
                updated[keyPath: keyPath] = $0
                viewModel.updateDraft(updated)
            }
        )
    }

    private func draftBoolBinding(_ keyPath: WritableKeyPath<MemberDraft, Bool>) -> Binding<Bool> {
        Binding(
            get: { viewModel.draft[keyPath: keyPath] },
            set: {
                var updated = viewModel.draft
                updated[keyPath: keyPath] = $0
                viewModel.updateDraft(updated)
            }
        )
    }

    private func localizedKey(_ key: String) -> LocalizedStringKey { LocalizedStringKey(key) }
}

private struct AdminMemberRowView: View {
    let tokens: ReguertaDesignTokens
    let member: Member
    let onToggleAdmin: (String) -> Void
    let onToggleActive: (String) -> Void

    private var localizedRoles: String {
        member.roles
            .sorted { lhs, rhs in lhs.rawValue < rhs.rawValue }
            .map(localizedRoleValue(_:))
            .joined(separator: ", ")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs + 2) {
            Text(member.displayName)
                .font(tokens.typography.bodySecondary.weight(.semibold))
            Text(member.normalizedEmail)
                .font(tokens.typography.bodySecondary)
            Text(localizedFormat(AccessL10nKey.roles, localizedRoles))
                .font(tokens.typography.label)
            Text(
                localizedFormat(
                    AccessL10nKey.authLinked,
                    Reguerta.l10n(member.authUid == nil ? AccessL10nKey.no : AccessL10nKey.yes)
                )
            )
                .font(tokens.typography.label)
            Text(
                localizedFormat(
                    AccessL10nKey.status,
                    Reguerta.l10n(member.isActive ? AccessL10nKey.statusActive : AccessL10nKey.statusInactive)
                )
            )
            .font(tokens.typography.label)

            HStack {
                Button {
                    onToggleAdmin(member.id)
                } label: {
                    Text(localizedKey(member.isAdmin ? AccessL10nKey.revokeAdmin : AccessL10nKey.grantAdmin))
                }
                Button {
                    onToggleActive(member.id)
                } label: {
                    Text(localizedKey(member.isActive ? AccessL10nKey.deactivate : AccessL10nKey.activate))
                }
            }
        }
        .padding(tokens.spacing.sm + 2)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(tokens.colors.surfaceSecondary)
        .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
    }

    private func localizedKey(_ key: String) -> LocalizedStringKey { LocalizedStringKey(key) }

    private func localizedFormat(_ key: String, _ argument: String) -> LocalizedStringKey {
        LocalizedStringKey("\(key) \(argument)")
    }
}

struct SettingsRouteView: View {
    private enum PlanningActionFocus: Hashable {
        case preview
        case stage
        case feedback
    }

    let tokens: ReguertaDesignTokens
    let session: AuthorizedSession?
    let shiftsViewModel: ShiftsFeatureViewModel
    @Bindable var productsViewModel: ProductsRouteViewModel
    let isDevelopImpersonationEnabled: Bool
    @Binding var isImpersonationExpanded: Bool
    @AppStorage(AppAppearance.storageKey) private var appAppearanceRawValue = AppAppearance.system.rawValue
    @AccessibilityFocusState(for: .voiceOver) private var planningActionFocus: PlanningActionFocus?
    let nowOverrideMillis: Int64?
    let onClearImpersonation: () -> Void
    let onImpersonate: (String) -> Void
    let onSetNowOverrideMillis: (Int64?) -> Void
    let onShiftNowByDays: (Int) -> Void

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                SettingsScopeHeaderView(
                    tokens: tokens,
                    titleKey: AccessL10nKey.settingsScopeGeneral
                )
                SettingsAppearanceSectionView(
                    tokens: tokens,
                    appearanceRawValue: $appAppearanceRawValue
                )

                if let session, session.member.isProducer {
                    Divider()
                        .overlay(tokens.colors.borderSubtle)
                    SettingsScopeHeaderView(
                        tokens: tokens,
                        titleKey: AccessL10nKey.settingsScopeProducer
                    )
                    SettingsVacationModeSectionView(
                        tokens: tokens,
                        isEnabled: !session.member.producerCatalogEnabled,
                        isSaving: productsViewModel.isUpdatingCatalogVisibility,
                        onChanged: productsViewModel.requestVacationModeChange
                    )
                }

                if let session, session.member.isAdmin {
                    Divider()
                        .overlay(tokens.colors.borderSubtle)
                    SettingsScopeHeaderView(
                        tokens: tokens,
                        titleKey: AccessL10nKey.settingsScopeAdmin
                    )
                    settingsEcocestaPriceSection
                    adminDeliveryCalendarSection
                    Divider()
                        .overlay(tokens.colors.borderSubtle)
                    adminShiftPlanningSection
                }

                if isDevelopImpersonationEnabled, let session {
                    Divider()
                        .overlay(tokens.colors.borderSubtle)
                    SettingsDevelopSectionView(
                        tokens: tokens,
                        session: session,
                        isImpersonationExpanded: $isImpersonationExpanded,
                        nowOverrideMillis: nowOverrideMillis,
                        onClearImpersonation: onClearImpersonation,
                        onImpersonate: onImpersonate,
                        onSetNowOverrideMillis: onSetNowOverrideMillis,
                        onShiftNowByDays: onShiftNowByDays
                    )
                }
            }
            .padding(.bottom, tokens.spacing.sm)
        }
        .scrollDismissesKeyboard(.interactively)
    }

    @ViewBuilder
    private var adminDeliveryCalendarSection: some View {
        SettingsDeliveryCalendarSectionView(
            tokens: tokens,
            shiftsViewModel: shiftsViewModel
        )
    }

    private var adminShiftPlanningSection: some View {
        let previewProgress = shiftsViewModel.isRefreshingShiftsAfterActivation
            ? nil : shiftsViewModel.shiftPlanningPreviewProgressStatus
        return VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(localizedKey(AccessL10nKey.settingsShiftPlanningTitle))
                .font(tokens.typography.titleCard)
                .foregroundStyle(tokens.colors.textPrimary)
            Text(localizedKey(AccessL10nKey.settingsShiftPlanningSubtitle))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
            reguertaInputField(
                localizedKey(AccessL10nKey.settingsShiftPlanningDeliverySeason),
                text: shiftPlanningSeasonBinding(\.shiftPlanningDeliverySeasonInput),
                keyboardType: .numberPad,
                accessibilityIdentifier: "settings.shiftPlanning.deliverySeason"
            )
            reguertaInputField(
                localizedKey(AccessL10nKey.settingsShiftPlanningMarketSeason),
                text: shiftPlanningSeasonBinding(\.shiftPlanningMarketSeasonInput),
                keyboardType: .numberPad,
                accessibilityIdentifier: "settings.shiftPlanning.marketSeason"
            )
            reguertaButton(
                localizedKey(AccessL10nKey.settingsShiftPlanningActionPreview),
                isEnabled: hasValidShiftPlanningSeasons && shiftsViewModel.canStartShiftPlanningPreview,
                fullWidth: false,
                horizontalContentPadding: tokens.spacing.lg,
                accessibilityIdentifier: "settings.shiftPlanning.preview"
            ) {
                shiftsViewModel.requestShiftPlanningPreview()
                guard shiftsViewModel.pendingShiftPlanningRequest?.intent == .preview else { return }
                prepareForPlanningConfirmation()
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
            .accessibilityFocused($planningActionFocus, equals: .preview)
            if shiftsViewModel.isSubmittingShiftPlanningRequest {
                Text(localizedKey(AccessL10nKey.settingsShiftPlanningSubmitting))
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.textSecondary)
            }
            if let previewProgress {
                let messageKey = previewProgress == .processing
                    ? AccessL10nKey.settingsShiftPlanningPreviewProgressProcessing
                    : AccessL10nKey.settingsShiftPlanningPreviewProgressQueued
                shiftPlanningFeedbackCard(
                    titleKey: AccessL10nKey.settingsShiftPlanningPreviewProgressTitle,
                    messageKey: messageKey
                )
            } else {
                if shiftsViewModel.isRefreshingShiftsAfterActivation {
                    shiftPlanningFeedbackCard(
                        titleKey: AccessL10nKey.settingsShiftPlanningActivationRefreshTitle,
                        messageKey: AccessL10nKey.settingsShiftPlanningActivationRefreshMessage
                    )
                } else if let observation = shiftsViewModel.shiftPlanningObservation {
                    if observation.mode == .activate, observation.status == .completed {
                        shiftPlanningActivationFeedback
                    } else if observation.mode == .preview, observation.status == .failed {
                        shiftPlanningPreviewFailure(observation.failure)
                    } else {
                        Text(localizedKey(shiftPlanningStatusKey(observation)))
                            .font(tokens.typography.bodySecondary.weight(.semibold))
                            .foregroundStyle(tokens.colors.textPrimary)
                    }
                }
                if let summary = shiftsViewModel.shiftPlanningObservation?.completedSummary {
                    Text(
                        l10n(
                            AccessL10nKey.settingsShiftPlanningSummaryFormat,
                            l10n(AccessL10nKey.settingsShiftPlanningShiftCount, summary.delivery.generatedShiftCount),
                            l10n(AccessL10nKey.settingsShiftPlanningShiftCount, summary.market.generatedShiftCount)
                        )
                    )
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.textSecondary)
                }
                if shiftsViewModel.canStageLatestShiftPlanningPreview {
                    reguertaButton(localizedKey(AccessL10nKey.settingsShiftPlanningActionStage)) {
                        shiftsViewModel.requestShiftPlanningStage()
                        guard case .stage = shiftsViewModel.pendingShiftPlanningRequest?.intent else { return }
                        prepareForPlanningConfirmation()
                    }
                    .frame(maxWidth: .infinity)
                    .disabled(shiftsViewModel.isSubmittingShiftPlanningRequest)
                    .accessibilityFocused($planningActionFocus, equals: .stage)
                }
            }
            if previewProgress == nil, shiftsViewModel.isLoadingShiftPlanningCandidate {
                Text(localizedKey(AccessL10nKey.settingsShiftPlanningCandidateLoading))
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.textSecondary)
            }
            if previewProgress == nil, let candidate = shiftsViewModel.shiftPlanningCandidate {
                Text(
                    l10n(
                        AccessL10nKey.settingsShiftPlanningCandidateFormat,
                        l10n(AccessL10nKey.settingsShiftPlanningShiftCount, candidate.positionDocumentCount),
                        l10n(AccessL10nKey.settingsShiftPlanningAssignmentCount, candidate.assignmentPositionCount)
                    )
                )
                .font(tokens.typography.bodySecondary.weight(.semibold))
                .accessibilityAddTraits(.isHeader)
                VStack(alignment: .leading, spacing: tokens.spacing.md) {
                    ForEach(candidate.positions) { position in
                        planningCandidatePosition(position)
                    }
                }
            }
        }
        .onChange(of: shiftsViewModel.pendingShiftPlanningRequest?.intent) { previousIntent, currentIntent in
            guard currentIntent == nil, !shiftsViewModel.isSubmittingShiftPlanningRequest,
                  let previousIntent else { return }
            if shiftsViewModel.isShiftPlanningConfirmationBlocked {
                planningActionFocus = .feedback
                return
            }
            switch previousIntent {
            case .preview: planningActionFocus = .preview
            case .stage: planningActionFocus = .stage
            }
        }
    }

    private func shiftPlanningPreviewFailure(_ failure: ShiftPlanningFailure?) -> some View {
        let messageKey = switch failure?.code {
        case "insufficient_market_members":
            AccessL10nKey.settingsShiftPlanningPreviewFailureMarket
        case "insufficient_delivery_members":
            AccessL10nKey.settingsShiftPlanningPreviewFailureDelivery
        default:
            AccessL10nKey.settingsShiftPlanningPreviewFailureRetry
        }

        return shiftPlanningFeedbackCard(
            titleKey: AccessL10nKey.settingsShiftPlanningPreviewFailureTitle,
            messageKey: messageKey
        )
    }

    private func shiftPlanningFeedbackCard(titleKey: String, messageKey: String) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(localizedKey(titleKey))
                .font(tokens.typography.titleCard)
                .accessibilityAddTraits(.isHeader)
                .accessibilityFocused($planningActionFocus, equals: .feedback)
                .fixedSize(horizontal: false, vertical: true)
            Text(localizedKey(messageKey))
                .font(tokens.typography.body)
                .fixedSize(horizontal: false, vertical: true)
        }
        .foregroundStyle(tokens.colors.textPrimary)
        .padding(tokens.spacing.lg)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(tokens.colors.surfaceSecondary, in: RoundedRectangle(cornerRadius: tokens.radius.md))
    }

    private func planningCandidatePosition(_ position: ShiftPlanningCandidatePosition) -> some View {
        let typeKey = position.type == .delivery ? AccessL10nKey.shiftsTypeDelivery : AccessL10nKey.shiftsTypeMarket

        return VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(l10n(AccessL10nKey.settingsShiftPlanningPositionFormat, position.scheduledDate, l10n(typeKey)))
                .fontWeight(.semibold)

            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                ForEach(position.assignedUserIds, id: \.self) { userId in
                    Text(shiftPlanningMemberName(userId))
                }
                if let helperUserId = position.helperUserId {
                    Text(l10n(AccessL10nKey.settingsShiftPlanningHelperFormat, shiftPlanningMemberName(helperUserId)))
                        .foregroundStyle(tokens.colors.textSecondary)
                }
            }
            .padding(.leading, tokens.spacing.md)
        }
        .font(tokens.typography.label)
        .accessibilityElement(children: .combine)
    }

    private func prepareForPlanningConfirmation() {
        planningActionFocus = nil
        UIApplication.shared.sendAction(
            #selector(UIResponder.resignFirstResponder),
            to: nil,
            from: nil,
            for: nil
        )
    }

    private var hasValidShiftPlanningSeasons: Bool {
        guard let delivery = Int(shiftsViewModel.shiftPlanningDeliverySeasonInput),
              let market = Int(shiftsViewModel.shiftPlanningMarketSeasonInput) else { return false }
        return (2000...9998).contains(delivery) && (2000...9998).contains(market)
    }

    private func shiftPlanningSeasonBinding(
        _ keyPath: ReferenceWritableKeyPath<ShiftsFeatureViewModel, String>
    ) -> Binding<String> {
        Binding(
            get: { shiftsViewModel[keyPath: keyPath] },
            set: { shiftsViewModel[keyPath: keyPath] = String($0.filter(\.isNumber).prefix(4)) }
        )
    }

    private func localizedKey(_ key: String) -> LocalizedStringKey { LocalizedStringKey(key) }

    private func shiftPlanningStatusKey(_ observation: ShiftPlanningRequestObservation) -> String {
        switch observation.status {
        case .requested:
            return AccessL10nKey.settingsShiftPlanningStatusRequested
        case .processing:
            return AccessL10nKey.settingsShiftPlanningStatusProcessing
        case .completed:
            return AccessL10nKey.settingsShiftPlanningStatusCompleted
        case .failed:
            return AccessL10nKey.settingsShiftPlanningStatusFailed
        }
    }

    private func shiftPlanningMemberName(_ userId: String) -> String {
        shiftsViewModel.currentSession?.members.first { $0.id == userId }?.displayName ?? userId
    }

}

private extension SettingsRouteView {
    var shiftPlanningActivationFeedback: some View {
        let confirmed = shiftsViewModel.isShiftPlanningActivationReadBackConfirmed
        return shiftPlanningFeedbackCard(
            titleKey: confirmed
                ? AccessL10nKey.settingsShiftPlanningActivationUpdatedTitle
                : AccessL10nKey.settingsShiftPlanningActivationPendingTitle,
            messageKey: confirmed
                ? AccessL10nKey.settingsShiftPlanningActivationUpdatedMessage
                : AccessL10nKey.settingsShiftPlanningActivationPendingMessage
        )
    }
}
