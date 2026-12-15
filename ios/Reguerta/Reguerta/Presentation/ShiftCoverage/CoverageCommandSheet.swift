import SwiftUI

struct CoverageCommandSheet: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.reguertaTokens) private var tokens
    let model: CoverageRouteViewModel
    @Bindable var draft: CoverageCommandDraft

    private var isReportingAbsence: Bool { draft.action == .open }
    private var usesStyledReason: Bool { isReportingAbsence || draft.action == .cancel }
    private var showsFormTitle: Bool { usesCardLayout || dynamicTypeSize.isAccessibilitySize }

    private var usesCardLayout: Bool {
        switch draft.action {
        case .open, .volunteer, .withdrawVolunteer, .cancel: true
        default: false
        }
    }

    private var confirmationNote: String {
        switch draft.action {
        case .volunteer: CoverageCopy.text("volunteer_note")
        case .withdrawVolunteer: CoverageCopy.text("withdraw_volunteer_note")
        case .cancel: CoverageCopy.text("cancel_note")
        case .complete: CoverageCopy.text("complete_note")
        default: CoverageCopy.text("confirm_note")
        }
    }

    private var sheetDetents: Set<PresentationDetent> {
        guard !dynamicTypeSize.isAccessibilitySize else { return [.large] }
        switch draft.action {
        case .volunteer, .withdrawVolunteer: return [.medium, .large]
        default: return [.large]
        }
    }

    var body: some View {
        NavigationStack {
            TimelineView(.periodic(from: .now, by: 1)) { _ in
                Form {
                    if showsFormTitle {
                        Text(CoverageCopy.text("action_\(draft.action.rawValue)"))
                            .font(usesCardLayout ? tokens.typography.titleDialog : .title.bold())
                            .foregroundStyle(usesCardLayout ? tokens.colors.textPrimary : Color.primary)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityAddTraits(.isHeader)
                            .listRowBackground(usesCardLayout ? tokens.colors.surfaceSecondary : nil)
                    }
                    Text(confirmationNote)
                        .font(usesCardLayout ? tokens.typography.bodyDialog : nil)
                        .foregroundStyle(usesCardLayout ? tokens.colors.textPrimary : Color.primary)
                        .listRowBackground(usesCardLayout ? tokens.colors.surfaceSecondary : nil)
                    if isReportingAbsence {
                        absenceShiftPicker
                    }
                    if draft.needsMember {
                        memberPicker
                    }
                    if draft.needsReason {
                        TextField(CoverageCopy.text("reason"), text: $draft.reason, axis: .vertical)
                            .font(usesStyledReason ? tokens.typography.body : nil)
                            .foregroundStyle(usesStyledReason ? tokens.colors.textPrimary : Color.primary)
                            .lineLimit(usesStyledReason ? 2... : 1...)
                            .frame(
                                minHeight: usesStyledReason ? tokens.layout.minimumTouchTarget : nil,
                                alignment: .leading
                            )
                            .listRowBackground(usesStyledReason ? tokens.colors.surfaceSecondary : nil)
                            .accessibilityIdentifier("coverage.reason")
                    }
                    if draft.needsDeadline {
                        DatePicker(CoverageCopy.text("deadline"), selection: $draft.deadline)
                    }
                    if usesCardLayout {
                        Section {
                            styledConfirmButton
                        }
                    } else {
                        Button(CoverageCopy.text("confirm")) { Task { await model.confirmDraft() } }
                            .disabled(!model.canConfirmDraft)
                            .accessibilityIdentifier("coverage.confirm")
                    }
                }
                .listSectionSpacing(usesCardLayout ? .custom(tokens.spacing.sm) : .default)
            }
            .reguertaCoverageScrollSurface(tokens: tokens, isEnabled: usesCardLayout)
            .navigationTitle(showsFormTitle ? "" : CoverageCopy.text("action_\(draft.action.rawValue)"))
            .navigationBarTitleDisplayMode(showsFormTitle ? .inline : .automatic)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if usesCardLayout {
                        Button {
                            model.draft = nil
                        } label: {
                            Image(systemName: "xmark")
                        }
                        .accessibilityLabel(LocalizedStringKey(AccessL10nKey.commonActionClose))
                    } else {
                        Button(CoverageCopy.text("dismiss")) { model.draft = nil }
                    }
                }
            }
        }
        .presentationDetents(sheetDetents)
    }

    private var styledConfirmButton: some View {
        let isCancellation = draft.action == .cancel
        return reguertaButton(
            isCancellation ? "coverage.confirm_cancellation" : "coverage.confirm",
            variant: isCancellation ? .destructive : .primary,
            isEnabled: model.canConfirmDraft,
            accessibilityIdentifier: "coverage.confirm"
        ) {
            Task { await model.confirmDraft() }
        }
        .listRowBackground(Color.clear)
    }

    @ViewBuilder
    private var memberPicker: some View {
        if isReportingAbsence {
            let selectedMember = draft.members.first { $0.memberId == draft.memberId }
            absencePickerMenu(
                title: CoverageCopy.text("member"),
                value: selectedMember?.displayName ?? CoverageCopy.text("choose"),
                selection: $draft.memberId
            ) {
                memberOptions
            }
            .accessibilityIdentifier("coverage.member")
        } else {
            Picker(CoverageCopy.text("member"), selection: $draft.memberId) {
                memberOptions
            }
            .accessibilityIdentifier("coverage.member")
        }
    }

    @ViewBuilder
    private var memberOptions: some View {
        Text(CoverageCopy.text("choose")).tag("")
        ForEach(draft.members) { member in Text(member.displayName).tag(member.memberId) }
    }

    @ViewBuilder
    private var absenceShiftPicker: some View {
        if dynamicTypeSize.isAccessibilitySize {
            Picker(CoverageCopy.text("shift"), selection: $draft.shiftId) {
                shiftOptions
            }
            .pickerStyle(.inline)
            .font(tokens.typography.body)
            .foregroundStyle(tokens.colors.textPrimary)
            .listRowBackground(tokens.colors.surfaceSecondary)
        } else {
            absencePickerMenu(
                title: CoverageCopy.text("shift"),
                value: draft.selectedShift.map(CoverageCopy.shiftLabel) ?? CoverageCopy.text("choose"),
                selection: $draft.shiftId
            ) {
                shiftOptions
            }
        }
    }

    private var shiftOptions: some View {
        ForEach(draft.shifts) { shift in
            Text(CoverageCopy.shiftLabel(shift))
                .fixedSize(horizontal: false, vertical: dynamicTypeSize.isAccessibilitySize)
                .tag(shift.shiftId)
        }
    }

    private func absencePickerMenu<Options: View>(
        title: String,
        value: String,
        selection: Binding<String>,
        @ViewBuilder options: () -> Options
    ) -> some View {
        Menu {
            Picker(title, selection: selection) {
                options()
            }
            .pickerStyle(.inline)
        } label: {
            LabeledContent {
                HStack(spacing: tokens.spacing.xs) {
                    Text(value)
                        .multilineTextAlignment(.trailing)
                        .fixedSize(horizontal: false, vertical: true)
                    Image(systemName: "chevron.up.chevron.down")
                        .imageScale(.small)
                        .accessibilityHidden(true)
                }
                .foregroundStyle(tokens.colors.actionPrimary)
            } label: {
                Text(title)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .font(tokens.typography.body)
            .foregroundStyle(tokens.colors.textPrimary)
            .frame(maxWidth: .infinity, minHeight: tokens.layout.minimumTouchTarget)
            .contentShape(Rectangle())
        }
        .menuIndicator(.hidden)
        .accessibilityLabel(Text(title))
        .accessibilityValue(Text(value))
        .listRowBackground(tokens.colors.surfaceSecondary)
    }
}

#if DEBUG
#Preview("Ensayo local", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    if let draft = model.draft {
        CoverageCommandSheet(model: model, draft: draft)
    } else {
        ProgressView().task {
            await model.coverage.refresh()
            model.present(.open)
        }
    }
}

#Preview("Cancelar solicitud", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    if let draft = model.draft {
        CoverageCommandSheet(model: model, draft: draft)
    } else {
        ProgressView().task {
            await model.coverage.refresh()
            model.present(.cancel, item: model.coverage.caseItem("preview-case"))
        }
    }
}
#endif
