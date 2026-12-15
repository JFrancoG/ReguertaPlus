import SwiftUI

struct CoverageAdministrationCommandSheet: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.reguertaTokens) private var tokens
    @FocusState private var isReasonFocused: Bool
    let model: CoverageRouteViewModel
    @Bindable var draft: CoverageAdministrationDraft

    var body: some View {
        let allowsMedium = !dynamicTypeSize.isAccessibilitySize
        VStack(spacing: 0) {
            sheetHeader
            ScrollView {
                VStack(spacing: tokens.spacing.lg) {
                    switch draft.subject {
                    case .reconcile(let member), .permanentDeparture(let member):
                        memberDetails(for: member)
                    case .spacing(let candidate):
                        spacingDetails(for: candidate)
                    }
                    if draft.needsReason {
                        reasonField
                    }
                    confirmationAction
                }
                .padding(.horizontal, tokens.layout.compactHorizontalPadding)
                .padding(.vertical, tokens.spacing.md)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if isReasonFocused {
                hideKeyboardButton
                    .frame(maxWidth: .infinity, alignment: .trailing)
                    .padding(.horizontal, tokens.layout.compactHorizontalPadding)
                    .background(tokens.colors.surfacePrimary)
            }
        }
        .background(tokens.colors.surfacePrimary.ignoresSafeArea())
        .presentationDetents(allowsMedium ? [.medium, .large] : [.large])
    }

    private var sheetHeader: some View {
        let stacksTitle = draft.needsReason && dynamicTypeSize.isAccessibilitySize
        let layout = stacksTitle
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: tokens.spacing.xs))
            : AnyLayout(HStackLayout(spacing: tokens.spacing.sm))
        let titleKey = "coverage.\(draft.titleKey)"
        let closeAction = ReguertaHeaderAction(
            systemImageName: "xmark",
            accessibilityLabel: .localized(AccessL10nKey.commonActionClose),
            accessibilityIdentifier: "coverage.admin.close"
        ) {
            isReasonFocused = false
            model.administrationDraft = nil
        }

        return layout {
            ReguertaGlassIconButton(iconAction: closeAction)
            Text(LocalizedStringKey(titleKey))
                .font(tokens.typography.titleDialog)
                .foregroundStyle(tokens.colors.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, tokens.layout.compactHorizontalPadding)
        .padding(.top, tokens.spacing.xs)
    }

    private func memberDetails(for member: ShiftCoverageAdministrationSnapshot.Member) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(member.displayName).font(tokens.typography.titleCard)
            Text(CoverageCopy.administrationAccountStatus(member.sourceActive))
            if draft.isPermanentDeparture {
                let label = CoverageCopy.text("admin_pending_credits")
                let count = member.credits.reduce(0) { $0 + $1.pendingCount }
                Text("coverage.admin_count \(label) \(count.formatted())")
            }
            Text(CoverageCopy.text(draft.noteKey))
        }
        .font(tokens.typography.bodyDialog)
        .foregroundStyle(tokens.colors.textPrimary)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func spacingDetails(for candidate: ShiftCoverageAdministrationSnapshot.SpacingCandidate) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(candidate.displayName).font(tokens.typography.titleCard)
            spacingTurn(
                "coverage.admin_spacing_previous",
                date: candidate.previousDate,
                round: candidate.previousRoundNumber
            )
            spacingTurn("coverage.admin_spacing_proposed", date: candidate.date, round: candidate.roundNumber)
            Text("coverage.admin_spacing_confirmation")
        }
        .font(tokens.typography.bodyDialog)
        .foregroundStyle(tokens.colors.textPrimary)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func spacingTurn(_ title: LocalizedStringKey, date: String, round: Int64) -> some View {
        let day = CoverageCopy.ordinaryDateLabel(date)
        let roundLabel = CoverageCopy.text("admin_round")
        return VStack(alignment: .leading) {
            Text(title).font(tokens.typography.bodyDialog.bold())
            Text("coverage.admin_spacing_date_round \(day) \(roundLabel) \(round.formatted())")
        }
        .accessibilityElement(children: .combine)
    }

    private var reasonField: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text("coverage.reason")
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
                .accessibilityHidden(true)
            TextField("", text: $draft.reason, axis: .vertical)
                .textFieldStyle(.plain)
                .lineLimit(2 ... 3)
                .padding(tokens.spacing.sm)
                .background(tokens.colors.surfaceSecondary, in: RoundedRectangle(cornerRadius: tokens.radius.sm))
                .focused($isReasonFocused)
                .accessibilityLabel(Text("coverage.reason"))
                .accessibilityIdentifier("coverage.admin.reason")
        }
        .font(tokens.typography.bodyDialog)
        .foregroundStyle(tokens.colors.textPrimary)
    }

    private var hideKeyboardButton: some View {
        let action = ReguertaHeaderAction(
            systemImageName: "keyboard.chevron.compact.down",
            accessibilityLabel: .localized("coverage.hide_keyboard"),
            accessibilityIdentifier: "coverage.admin.hideKeyboard"
        ) {
            isReasonFocused = false
        }
        return ReguertaGlassIconButton(iconAction: action)
    }

    @ViewBuilder
    private var confirmationAction: some View {
        if draft.spacingCandidate != nil {
            TimelineView(.periodic(from: .now, by: 1)) { _ in
                confirmButton
            }
        } else {
            confirmButton
        }
    }

    private var confirmButton: some View {
        let title: LocalizedStringKey = draft.isPermanentDeparture
            ? "coverage.admin_departure_button" : "coverage.confirm"
        let usesWideButton = draft.isPermanentDeparture && dynamicTypeSize.isAccessibilitySize
        return reguertaButton(
            title,
            variant: draft.isPermanentDeparture ? .destructive : .primary,
            isEnabled: model.canConfirmAdministration,
            fullWidth: usesWideButton,
            horizontalContentPadding: tokens.spacing.lg,
            cornerRadius: usesWideButton ? tokens.radius.lg : nil,
            accessibilityIdentifier: "coverage.admin.confirm"
        ) {
            Task { await model.confirmAdministration() }
        }
        .multilineTextAlignment(.center)
    }
}

#if DEBUG
#Preview("Baja permanente", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    @Previewable @State var draft = CoverageAdministrationDraft(
        subject: .permanentDeparture(CoveragePreviewAccess.administration.members[0]),
        environment: .develop,
        expectedPolicyRevision: CoveragePreviewAccess.administration.policyRevision
    )
    CoverageAdministrationCommandSheet(model: model, draft: draft)
        .task {
            await CoverageAdministrationPreview.prepare(model)
            if let prepared = model.administrationDraft {
                draft = prepared
            }
        }
}

#Preview("Excepción de separación", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    @Previewable @State var draft = CoverageAdministrationDraft(
        subject: .spacing(CoveragePreviewAccess.administration.spacingCandidates[0]),
        environment: .develop,
        expectedPolicyRevision: CoveragePreviewAccess.administration.policyRevision
    )
    CoverageAdministrationCommandSheet(model: model, draft: draft)
        .task {
            await CoverageAdministrationPreview.prepare(model, spacing: true)
            if let prepared = model.administrationDraft {
                draft = prepared
            }
        }
}
#endif
