import SwiftUI

struct CoverageCommandFormSheet: View {
    private enum InputField: Hashable { case reason, deadline }
    private static let standardActionWidth: CGFloat = 196

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.reguertaTokens) private var tokens
    @FocusState private var focusedField: InputField?
    let model: CoverageRouteViewModel
    @Bindable var draft: CoverageCommandDraft

    private var reportsFailure: Bool { draft.action == .fail }
    private var isAdministrativeOffer: Bool { draft.action == .offerAdmin }
    private var usesOutlinedReason: Bool { isAdministrativeOffer || draft.action == .resumeAdmin }
    private var formSpacing: CGFloat {
        isAdministrativeOffer && !dynamicTypeSize.isAccessibilitySize ? tokens.spacing.md : tokens.spacing.lg
    }
    private var confirmationNote: LocalizedStringResource {
        switch draft.action {
        case .offerAdmin: "coverage.offer_admin_note"
        case .resumeAdmin: "coverage.resume_admin_note"
        default: "coverage.confirm_note"
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            sheetHeader
            ScrollView {
                VStack(spacing: formSpacing) {
                    Text(confirmationNote)
                        .font(tokens.typography.bodyDialog)
                        .foregroundStyle(tokens.colors.textPrimary)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if isAdministrativeOffer {
                        memberField
                    }
                    if draft.needsReason {
                        reasonField
                    }
                    if draft.usesDeadlineMinutes {
                        deadlineAndConfirmation
                    } else if reportsFailure {
                        confirmButton
                    } else {
                        TimelineView(.periodic(from: .now, by: 1)) { _ in
                            confirmButton
                        }
                    }
                }
                .padding(.horizontal, tokens.layout.compactHorizontalPadding)
                .padding(.top, isAdministrativeOffer ? tokens.spacing.sm : tokens.spacing.md)
                .padding(.bottom, tokens.spacing.md)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if focusedField != nil {
                hideKeyboardButton
                    .frame(maxWidth: .infinity, alignment: .trailing)
                    .padding(.horizontal, tokens.layout.compactHorizontalPadding)
                    .background(tokens.colors.surfacePrimary)
            }
        }
        .background(tokens.colors.surfacePrimary.ignoresSafeArea())
        .presentationDetents(dynamicTypeSize.isAccessibilitySize ? [.large] : [.medium, .large])
    }

    private var sheetHeader: some View {
        let layout = dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: tokens.spacing.xs))
            : AnyLayout(HStackLayout(spacing: tokens.spacing.sm))
        let closeAction = ReguertaHeaderAction(
            systemImageName: "xmark",
            accessibilityLabel: .localized(AccessL10nKey.commonActionClose),
            accessibilityIdentifier: "coverage.dismiss"
        ) {
            guard model.draft?.id == draft.id else { return }
            focusedField = nil
            model.draft = nil
        }

        return layout {
            ReguertaGlassIconButton(iconAction: closeAction)
            Text(CoverageCopy.text("action_\(draft.action.rawValue)"))
                .font(tokens.typography.titleDialog)
                .foregroundStyle(tokens.colors.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, tokens.layout.compactHorizontalPadding)
        .padding(.top, tokens.spacing.xs)
    }

    private var memberField: some View {
        let selectedMember = draft.members.first { $0.memberId == draft.memberId }
        let placeholder = draft.members.isEmpty ? "no_offer_members" : "choose_member"
        let value = selectedMember?.displayName ?? CoverageCopy.text(placeholder)
        let valueColor = selectedMember == nil ? tokens.colors.textSecondary : tokens.colors.textPrimary
        return VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text("coverage.member")
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
                .accessibilityHidden(true)
            Menu {
                Picker(CoverageCopy.text("member"), selection: $draft.memberId) {
                    Text("coverage.choose_member").tag("")
                    ForEach(draft.members) { member in
                        Text(member.displayName).tag(member.memberId)
                    }
                }
                .pickerStyle(.inline)
            } label: {
                HStack(spacing: tokens.spacing.sm) {
                    Text(value)
                        .font(tokens.typography.bodyDialog)
                        .foregroundStyle(valueColor)
                        .fixedSize(horizontal: false, vertical: true)
                        .multilineTextAlignment(.leading)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.down")
                        .foregroundStyle(tokens.colors.actionPrimary)
                        .accessibilityHidden(true)
                }
                .padding(tokens.spacing.sm)
                .frame(minHeight: tokens.layout.minimumTouchTarget)
                .overlay {
                    RoundedRectangle(cornerRadius: tokens.radius.sm).strokeBorder(tokens.colors.textSecondary)
                }
                .contentShape(Rectangle())
            }
            .menuIndicator(.hidden)
            .disabled(draft.members.isEmpty)
            .accessibilityLabel(Text("coverage.member"))
            .accessibilityValue(Text(value))
            .accessibilityIdentifier("coverage.member")
        }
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
                .overlay {
                    if usesOutlinedReason {
                        RoundedRectangle(cornerRadius: tokens.radius.sm)
                            .strokeBorder(inputBorderColor(for: .reason))
                            .allowsHitTesting(false)
                    }
                }
                .focused($focusedField, equals: .reason)
                .accessibilityLabel(Text("coverage.reason"))
                .accessibilityIdentifier("coverage.reason")
        }
        .font(tokens.typography.bodyDialog)
        .foregroundStyle(tokens.colors.textPrimary)
    }

    private func inputBorderColor(for field: InputField) -> Color {
        if focusedField == field { return tokens.colors.actionPrimary }
        return usesOutlinedReason ? tokens.colors.textSecondary : tokens.colors.borderSubtle
    }

    @ViewBuilder
    private var deadlineAndConfirmation: some View {
        if isAdministrativeOffer {
            VStack(spacing: tokens.spacing.md) {
                deadlineInput
                TimelineView(.periodic(from: .now, by: 1)) { _ in
                    VStack(spacing: formSpacing) {
                        deadlineStatus
                        confirmButton
                    }
                }
            }
        } else {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                deadlineInput
                deadlineStatus
            }
            TimelineView(.periodic(from: .now, by: 1)) { _ in
                confirmButton
            }
        }
    }

    private var deadlineInput: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text("coverage.minutes")
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
                .accessibilityHidden(true)
            TextField("", text: $draft.deadlineMinutes)
                .textFieldStyle(.plain)
                .keyboardType(.numberPad)
                .font(tokens.typography.bodyDialog)
                .foregroundStyle(tokens.colors.textPrimary)
                .padding(.horizontal, tokens.spacing.sm)
                .frame(minHeight: tokens.layout.minimumTouchTarget)
                .overlay {
                    RoundedRectangle(cornerRadius: tokens.radius.sm)
                        .strokeBorder(inputBorderColor(for: .deadline))
                        .allowsHitTesting(false)
                }
                .focused($focusedField, equals: .deadline)
                .accessibilityLabel(Text("coverage.minutes"))
                .accessibilityIdentifier("coverage.deadline")
        }
    }

    @ViewBuilder
    private var deadlineStatus: some View {
        if let expires = draft.offerExpiresAtMillis, !isAdministrativeOffer || expires > model.coverage.nowMillis {
            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                Text("coverage.offer_expiry \(CoverageCopy.date(expires))")
                    .font(tokens.typography.bodyDialog)
                    .foregroundStyle(tokens.colors.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(tokens.spacing.sm)
                    .background(tokens.colors.surfaceSecondary, in: RoundedRectangle(cornerRadius: tokens.radius.sm))
                if !isAdministrativeOffer {
                    Text("coverage.deadline_bounded")
                        .font(tokens.typography.label)
                        .foregroundStyle(tokens.colors.textSecondary)
                }
            }
            .accessibilityElement(children: .combine)
        } else if isAdministrativeOffer && !draft.deadlineMinutes.trimmingCharacters(in: .whitespaces).isEmpty {
            Text("coverage.invalid_response_window")
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.feedbackError)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var hideKeyboardButton: some View {
        let action = ReguertaHeaderAction(
            systemImageName: "keyboard.chevron.compact.down",
            accessibilityLabel: .localized("coverage.hide_keyboard"),
            accessibilityIdentifier: "coverage.hideKeyboard"
        ) {
            focusedField = nil
        }
        return ReguertaGlassIconButton(iconAction: action)
    }

    private var confirmButton: some View {
        let maxWidth = isAdministrativeOffer && !dynamicTypeSize.isAccessibilitySize ? Self.standardActionWidth : nil
        return reguertaButton(
            "coverage.confirm",
            variant: reportsFailure ? .destructive : .primary,
            isEnabled: model.canConfirmDraft,
            fullWidth: isAdministrativeOffer,
            horizontalContentPadding: tokens.spacing.lg,
            accessibilityIdentifier: "coverage.confirm"
        ) {
            Task {
                guard model.draft?.id == draft.id else { return }
                await model.confirmDraft()
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: maxWidth)
    }
}

#if DEBUG
#Preview("Marcar como no realizada", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model(acceptedCase: true).route
    if let draft = model.draft {
        CoverageCommandFormSheet(model: model, draft: draft)
    } else {
        ProgressView().task {
            await model.coverage.refresh()
            guard let item = model.coverage.caseItem("preview-case") else { return }
            model.present(.fail, item: item)
        }
    }
}
#endif
