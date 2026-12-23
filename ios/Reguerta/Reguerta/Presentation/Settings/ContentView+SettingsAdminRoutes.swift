import SwiftUI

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
    let tokens: ReguertaDesignTokens
    let session: AuthorizedSession?
    let shiftsViewModel: ShiftsFeatureViewModel
    let productsViewModel: ProductsRouteViewModel
    let isTestClockEnabled: Bool
    let isDevelopImpersonationEnabled: Bool
    @Binding var isImpersonationExpanded: Bool
    @AppStorage(AppAppearance.storageKey) private var appAppearanceRawValue = AppAppearance.system.rawValue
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

                if isTestClockEnabled {
                    Divider()
                        .overlay(tokens.colors.borderSubtle)
                    SettingsTestClockSectionView(
                        tokens: tokens,
                        nowOverrideMillis: nowOverrideMillis,
                        onSetNowOverrideMillis: onSetNowOverrideMillis,
                        onShiftNowByDays: onShiftNowByDays
                    )
                }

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
                        onChanged: { enabled in
                            Task { await productsViewModel.setVacationModeEnabled(enabled) }
                        }
                    )
                }

                if let session, session.member.isAdmin {
                    Divider()
                        .overlay(tokens.colors.borderSubtle)
                    SettingsScopeHeaderView(
                        tokens: tokens,
                        titleKey: AccessL10nKey.settingsScopeAdmin
                    )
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
                        onClearImpersonation: onClearImpersonation,
                        onImpersonate: onImpersonate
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
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(localizedKey(AccessL10nKey.settingsShiftPlanningTitle))
                .font(tokens.typography.titleCard)
                .foregroundStyle(tokens.colors.textPrimary)
            Text(localizedKey(AccessL10nKey.settingsShiftPlanningSubtitle))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
            TextField(
                localizedKey(AccessL10nKey.settingsShiftPlanningDeliverySeason),
                text: shiftPlanningSeasonBinding(\.shiftPlanningDeliverySeasonInput)
            )
            .keyboardType(.numberPad)
            .textFieldStyle(.roundedBorder)
            TextField(
                localizedKey(AccessL10nKey.settingsShiftPlanningMarketSeason),
                text: shiftPlanningSeasonBinding(\.shiftPlanningMarketSeasonInput)
            )
            .keyboardType(.numberPad)
            .textFieldStyle(.roundedBorder)
            reguertaButton(localizedKey(AccessL10nKey.settingsShiftPlanningActionPreview)) {
                shiftsViewModel.requestShiftPlanningPreview()
            }
            .frame(maxWidth: .infinity)
            .disabled(!hasValidShiftPlanningSeasons)
            .disabled(shiftsViewModel.isSubmittingShiftPlanningRequest)
            if shiftsViewModel.isSubmittingShiftPlanningRequest {
                Text(localizedKey(AccessL10nKey.settingsShiftPlanningSubmitting))
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.textSecondary)
            }
            if let observation = shiftsViewModel.shiftPlanningObservation {
                Text(localizedKey(shiftPlanningStatusKey(observation)))
                    .font(tokens.typography.bodySecondary.weight(.semibold))
                    .foregroundStyle(tokens.colors.textPrimary)
                if let summary = observation.completedSummary {
                    Text(
                        l10n(
                            AccessL10nKey.settingsShiftPlanningSummaryFormat,
                            summary.delivery.generatedShiftCount,
                            summary.market.generatedShiftCount
                        )
                    )
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.textSecondary)
                }
                if shiftsViewModel.canStageLatestShiftPlanningPreview {
                    reguertaButton(localizedKey(AccessL10nKey.settingsShiftPlanningActionStage)) {
                        shiftsViewModel.requestShiftPlanningStage()
                    }
                    .frame(maxWidth: .infinity)
                    .disabled(shiftsViewModel.isSubmittingShiftPlanningRequest)
                }
            }
            if shiftsViewModel.isLoadingShiftPlanningCandidate {
                Text(localizedKey(AccessL10nKey.settingsShiftPlanningCandidateLoading))
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.textSecondary)
            }
            if let candidate = shiftsViewModel.shiftPlanningCandidate {
                Text(
                    l10n(
                        AccessL10nKey.settingsShiftPlanningCandidateFormat,
                        candidate.positionDocumentCount,
                        candidate.assignmentPositionCount
                    )
                )
                .font(tokens.typography.bodySecondary.weight(.semibold))
                ForEach(candidate.positions) { position in
                    VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                        Text(
                            l10n(
                                AccessL10nKey.settingsShiftPlanningPositionFormat,
                                position.scheduledDate,
                                l10n(
                                    position.type == .delivery
                                        ? AccessL10nKey.shiftsTypeDelivery
                                        : AccessL10nKey.shiftsTypeMarket
                                ),
                                position.assignedUserIds.map(shiftPlanningMemberName).joined(separator: ", ")
                            )
                        )
                        .font(tokens.typography.label)
                        if let helperUserId = position.helperUserId {
                            Text(
                                l10n(
                                    AccessL10nKey.settingsShiftPlanningHelperFormat,
                                    shiftPlanningMemberName(helperUserId)
                                )
                            )
                            .font(tokens.typography.label)
                            .foregroundStyle(tokens.colors.textSecondary)
                        }
                    }
                    .accessibilityElement(children: .combine)
                }
            }
        }
        .alert(
            localizedKey(shiftPlanningConfirmationTitleKey),
            isPresented: Binding(
                get: { shiftsViewModel.pendingShiftPlanningRequest != nil },
                set: { presented in
                    if !presented {
                        shiftsViewModel.dismissShiftPlanningRequest()
                    }
                }
            )
        ) {
            Button(localizedKey(AccessL10nKey.commonActionCancel), role: .cancel) {
                shiftsViewModel.dismissShiftPlanningRequest()
            }
            Button(localizedKey(AccessL10nKey.commonActionConfirm)) {
                Task { await shiftsViewModel.confirmShiftPlanningRequest() }
            }
        } message: {
            Text(localizedKey(shiftPlanningConfirmationMessageKey))
        }
    }

    private var shiftPlanningConfirmationTitleKey: String {
        guard case .stage = shiftsViewModel.pendingShiftPlanningRequest?.intent else {
            return AccessL10nKey.settingsShiftPlanningAlertTitlePreview
        }
        return AccessL10nKey.settingsShiftPlanningAlertTitleStage
    }

    private var shiftPlanningConfirmationMessageKey: String {
        guard case .stage = shiftsViewModel.pendingShiftPlanningRequest?.intent else {
            return AccessL10nKey.settingsShiftPlanningAlertMessage
        }
        return AccessL10nKey.settingsShiftPlanningAlertMessageStage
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
        if shiftsViewModel.isRefreshingShiftsAfterActivation {
            return AccessL10nKey.settingsShiftPlanningStatusSyncing
        }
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
