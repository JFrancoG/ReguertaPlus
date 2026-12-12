import SwiftUI

struct CoverageAdministrationView: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.accessibilityVoiceOverEnabled) private var isVoiceOverEnabled
    @AccessibilityFocusState(for: .voiceOver) private var focusedAction: ActionFocus?
    @State private var returnFocus: (target: ActionFocus, session: ShiftCoverageSession)?
    @ScaledMetric(relativeTo: .body) private var contentSpacing: CGFloat = 12
    @Bindable var model: CoverageRouteViewModel

    enum ActionFocus: Hashable {
        case reconcile(String)
        case departure(String)
        case spacing(String)
    }

    var body: some View {
        List {
            Section {
                if model.hasCurrentSession, model.coverage.snapshot?.isAdmin == true,
                   let snapshot = model.coverage.administration {
                    introduction(isReadOnly: !snapshot.membershipWritable)
                        .listRowBackground(tokens.colors.surfaceSecondary)
                } else {
                    Text(CoverageCopy.text("admin_note"))
                }
                Button(CoverageCopy.text("refresh")) { Task { await model.coverage.refreshAdministration() } }
                    .disabled(model.coverage.isBusy)
                    .accessibilityIdentifier("coverage.admin.refresh")
            }
            CoverageFeedbackSection(model: model.coverage)
            if model.hasCurrentSession, let snapshot = model.coverage.administration,
               model.coverage.snapshot?.isAdmin == true {
                membersSection(snapshot)
                spacingSection(snapshot)
            }
        }
        .navigationTitle(CoverageCopy.text("admin_title"))
        .navigationBarTitleDisplayMode(.inline)
        .task { await model.coverage.refreshAdministration() }
        .sheet(item: $model.administrationDraft, onDismiss: restoreActionFocus) { draft in
            CoverageAdministrationCommandSheet(model: model, draft: draft)
        }
        .onChange(of: model.coverage.session) {
            returnFocus = nil
            focusedAction = nil
        }
    }

    private func introduction(isReadOnly: Bool) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(CoverageCopy.text("admin_list_note"))
            if isReadOnly {
                Divider()
                    .overlay(tokens.colors.borderSubtle.opacity(0.55))
                    .accessibilityHidden(true)
                Text(CoverageCopy.text("admin_read_only"))
            }
        }
        .font(tokens.typography.bodySecondary)
        .foregroundStyle(tokens.colors.textSecondary)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func membersSection(_ snapshot: ShiftCoverageAdministrationSnapshot) -> some View {
        Section {
            if snapshot.members.isEmpty {
                Text(CoverageCopy.text("admin_no_members"))
            }
            ForEach(snapshot.members) { member in
                CoverageAdministrativeMemberRow(
                    member: member,
                    writable: snapshot.membershipWritable,
                    model: model,
                    focus: $focusedAction
                ) { presentAdministration($0) }
            }
        } header: {
            sectionHeading("admin_members")
        }
        .listRowBackground(tokens.colors.surfaceSecondary)
        .font(tokens.typography.body)
        .foregroundStyle(tokens.colors.textPrimary)
    }

    private func spacingSection(_ snapshot: ShiftCoverageAdministrationSnapshot) -> some View {
        Section {
            Text(CoverageCopy.text("admin_spacing_list_note"))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
            if snapshot.spacingCandidates.isEmpty {
                Text(CoverageCopy.text(
                    snapshot.spacingUnavailableReason == nil ? "admin_no_spacing" : "admin_spacing_unavailable"
                ))
            }
            ForEach(snapshot.spacingCandidates) { candidate in
                VStack(alignment: .leading, spacing: contentSpacing) {
                    Text(candidate.displayName).font(tokens.typography.titleCard)
                    CoverageSpacingPairView(candidate: candidate, labelFont: tokens.typography.bodySecondary.bold())
                        .font(tokens.typography.bodySecondary)
                    reguertaButton(
                        "coverage.admin_spacing",
                        isEnabled: model.canAdminister,
                        fullWidth: false,
                        horizontalContentPadding: tokens.spacing.sm,
                        accessibilityIdentifier: "coverage.admin.spacing.\(candidate.id)"
                    ) {
                        presentAdministration(.spacing(candidate))
                    }
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
                    .accessibilityFocused($focusedAction, equals: .spacing(candidate.id))
                }
            }
        } header: {
            sectionHeading("admin_spacing_heading")
        }
        .listRowBackground(tokens.colors.surfaceSecondary)
        .font(tokens.typography.body)
        .foregroundStyle(tokens.colors.textPrimary)
    }

    private func sectionHeading(_ key: String) -> some View {
        Text(CoverageCopy.text(key))
            .font(tokens.typography.titleSection)
            .foregroundStyle(tokens.colors.textPrimary)
            .textCase(nil)
    }

    private func presentAdministration(_ subject: CoverageAdministrationDraft.Subject) {
        model.presentAdministration(subject)
        guard let draft = model.administrationDraft, let session = model.coverage.session else { return }
        let target: ActionFocus
        switch draft.subject {
        case .reconcile(let member): target = .reconcile(member.userId)
        case .permanentDeparture(let member): target = .departure(member.userId)
        case .spacing(let candidate): target = .spacing(candidate.id)
        }
        returnFocus = (target, session)
        focusedAction = nil
    }

    private func restoreActionFocus() {
        let origin = returnFocus
        returnFocus = nil
        guard isVoiceOverEnabled, let origin, origin.session == model.coverage.session,
              model.canAdminister, let snapshot = model.coverage.administration else { return }
        let isAvailable: Bool
        switch origin.target {
        case .reconcile(let userId):
            isAvailable = snapshot.membershipWritable && snapshot.members.contains { $0.userId == userId }
        case .departure(let userId):
            isAvailable = snapshot.membershipWritable && snapshot.members.contains {
                $0.userId == userId && $0.allowsPermanentDeparture
            }
        case .spacing(let id):
            isAvailable = snapshot.spacingCandidates.contains { $0.id == id }
        }
        guard isAvailable else { return }
        focusedAction = origin.target
    }
}

#if DEBUG
#Preview("Administración", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    NavigationStack { CoverageAdministrationView(model: model) }
        .task {
            await model.coverage.refresh()
            await model.coverage.refreshAdministration()
        }
}
#endif
