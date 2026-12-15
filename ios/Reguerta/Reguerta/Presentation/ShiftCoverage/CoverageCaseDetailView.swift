import SwiftUI

struct CoverageCaseDetailView: View {
    private static let standardActionWidth: CGFloat = 196
    private static let wideActionWidth: CGFloat = 224

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.reguertaTokens) private var tokens
    @AccessibilityFocusState(for: .voiceOver) private var focusedAction: ShiftCoverageCommand.Action?
    let model: CoverageRouteViewModel
    let caseId: String

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { _ in
            List {
                CoverageFeedbackSection(model: model.coverage)
                if model.hasCurrentSession, let item = model.coverage.caseItem(caseId) {
                    let actions = model.coverage.actions(for: item, showDisabled: true)
                    let isAdmin = model.coverage.snapshot?.isAdmin == true
                    let isAdminOffer = isAdmin && item.status == .offered
                    let isRecipientOffer = !isAdmin && item.status == .offered && item.offer.map {
                        $0.userId == model.coverage.snapshot?.memberId
                    } == true
                    let usesOfferLayout = isAdminOffer || isRecipientOffer
                    let isAdminOpen = isAdmin && item.status == .open
                    let isAdminSignup = isAdminOpen && item.selectionPhase == .volunteers
                    let isAdminVerifiedDraw = isAdminOpen && item.selectionPhase == .draw
                    let isAdminResolution = isAdminOpen && item.selectionPhase == .adminRequired
                    let usesAdminDrawLayout = isAdminVerifiedDraw
                        || (isAdminOpen && item.selectionPhase == .drawRequired)
                    let usesAdminOpenLayout = isAdminSignup || usesAdminDrawLayout || isAdminResolution
                        || (isAdminOpen && item.selectionPhase == .reserve)
                    let usesCoverageResultLayout = [.accepted, .completed, .failed, .cancelled].contains(item.status)
                    let usesStackedContext = usesOfferLayout || usesAdminOpenLayout || usesCoverageResultLayout
                    let deadline = CoverageCopy.caseDeadline(item, nowMillis: model.coverage.nowMillis)
                    Section {
                        caseHeading(item, emphasizesStatus: usesStackedContext)
                        if usesOfferLayout, let offer = item.offer {
                            offerPanel(offer)
                        } else if usesCoverageResultLayout, item.status != .cancelled,
                                  let accepted = item.acceptedUserId {
                            coverageMemberPanel(accepted, status: item.status)
                        }
                        if usesStackedContext {
                            stackedCaseContext(
                                item,
                                deadline: usesAdminOpenLayout ? deadline : nil,
                                showsReason: isAdmin
                            )
                        } else {
                            caseField("absent", value: model.coverage.memberName(item.absentUserId))
                        }
                        if !usesCoverageResultLayout, let accepted = item.acceptedUserId {
                            caseField("replacement", value: model.coverage.memberName(accepted))
                        }
                        if !usesStackedContext {
                            selectionPhase(item)
                        }
                        if !item.writable {
                            Text(CoverageCopy.text("read_only"))
                        }
                        if !usesOfferLayout, item.status == .offered, let offer = item.offer {
                            caseField("offer_recipient", value: model.coverage.memberName(offer.userId))
                            caseField("offer_deadline", value: CoverageCopy.date(offer.expiresAtMillis))
                        }
                        if !usesAdminOpenLayout, let deadline {
                            let usesHistoricalDeadline = usesCoverageResultLayout
                                || (usesOfferLayout && item.selectionPhase == .adminRequired)
                            deadlineRow(deadline, usesHistoricalDeadline: usesHistoricalDeadline)
                        }
                        if let administration = item.administration {
                            if !usesStackedContext {
                                caseField("reason", value: administration.reason)
                            }
                            if item.status == .open, let incident = administration.drawFailure {
                                if let message = CoverageCopy.drawFailure(incident.code) {
                                    Text(message)
                                }
                                if actions.contains(.revealDraw) {
                                    Text("coverage.draw_retry_round")
                                } else if item.selectionPhase == .adminRequired,
                                          ["coverage_draw_provider_unavailable", "coverage_draw_provider_invalid"]
                                            .contains(incident.code) {
                                    Text("coverage.draw_admin_resolution")
                                }
                            }
                        }
                        if item.selectionPhase == .drawRequired, model.coverage.snapshot?.policy.drawAvailable != true {
                            Text(CoverageCopy.text("draw_unavailable"))
                        }
                    }
                    .font(tokens.typography.body)
                    .foregroundStyle(tokens.colors.textPrimary)
                    .listRowBackground(tokens.colors.surfaceSecondary)
                    if !actions.isEmpty {
                        let hasOfferResponsePair = isRecipientOffer
                            && actions.contains(.accept) && actions.contains(.decline)
                        let hasSharedAdminActionWidth = (usesAdminOpenLayout && actions.count > 1)
                            || (actions.contains(.expire) && actions.contains(.cancel))
                        let hasCenteredActions = hasSharedAdminActionWidth || hasOfferResponsePair
                            || actions.contains(.resumeAdmin)
                        let primaryAction = isAdminSignup
                            ? actions.first { $0 == .volunteer || $0 == .offerNext } : actions.first
                        let usesWideActions = isAdminSignup || usesAdminDrawLayout || isAdminResolution
                        let actionWidth = usesWideActions ? Self.wideActionWidth : Self.standardActionWidth
                        let usesStandardActionWidth = hasCenteredActions && !dynamicTypeSize.isAccessibilitySize
                        let maximumActionWidth = usesStandardActionWidth ? actionWidth : nil
                        Section {
                            VStack(spacing: tokens.spacing.sm) {
                                ForEach(actions, id: \.rawValue) { action in
                                    let help = isAdmin ? actionHelpMessage(action, item: item) : nil
                                    let centersAction = hasSharedAdminActionWidth || action == .resumeAdmin
                                        || (hasOfferResponsePair && (action == .accept || action == .decline))
                                    VStack(spacing: tokens.spacing.sm) {
                                        if let help {
                                            actionHelp(help)
                                        }
                                        actionButton(
                                            action,
                                            primary: primaryAction,
                                            item: item,
                                            compact: (isAdminOffer || usesAdminOpenLayout) && action == .cancel
                                                && !centersAction,
                                            usesCenteredLayout: centersAction
                                        )
                                        .frame(maxWidth: centersAction ? maximumActionWidth : nil)
                                        .fixedSize(horizontal: false, vertical: help != nil)
                                    }
                                }
                            }
                            .frame(maxWidth: hasCenteredActions ? .infinity : nil)
                            .listRowBackground(Color.clear)
                        }
                    }
                }
            }
        }
        .reguertaCoverageScrollSurface(tokens: tokens)
        .safeAreaInset(edge: .top, spacing: tokens.spacing.sm) {
            coverageScreenHeading(tokens: tokens)
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                coverageRefreshButton(model: model)
            }
        }
        .coverageDetailDialog(model: model, caseID: caseId)
        .onChange(of: model.draft?.action) { previous, current in
            if current?.confirmationDialogNoteKey != nil {
                focusedAction = nil
            } else if let previous, previous.confirmationDialogNoteKey != nil, current == nil,
                      let item = model.coverage.caseItem(caseId),
                      model.coverage.actions(for: item).contains(previous) {
                focusedAction = previous
            }
        }
    }

    @ViewBuilder
    private func selectionPhase(_ item: ShiftCoverageSnapshot.Case) -> some View {
        if item.status == .offered, item.selectionPhase == .adminRequired, item.offer?.source == .admin {
            Text("coverage.offer_sent_by_administration")
        } else if item.status == .open, item.selectionPhase == .adminRequired {
            Text(LocalizedStringKey(AccessL10nKey.shiftsNextPending))
        } else if let phase = item.selectionPhase {
            Text(CoverageCopy.text("phase_\(phase.rawValue)"))
        }
    }

    private func offerPanel(_ offer: ShiftCoverageSnapshot.Offer) -> some View {
        let recipient = model.coverage.memberName(offer.userId)
        let expiry = CoverageCopy.date(offer.expiresAtMillis)
        return detailPanel {
            stackedCaseField("coverage.offer_recipient", value: recipient, emphasized: true)
            stackedCaseField("coverage.offer_deadline", value: expiry, emphasized: true)
        }
    }

    private func detailPanel<Content: View>(@ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm, content: content)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(tokens.spacing.sm)
            .background(tokens.colors.surfacePrimary, in: RoundedRectangle(cornerRadius: tokens.radius.sm))
    }

    private func stackedCaseContext(
        _ item: ShiftCoverageSnapshot.Case,
        deadline: CoverageCopy.CaseDeadline?,
        showsReason: Bool
    ) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            selectionPhase(item)
            if let deadline {
                detailPanel {
                    stackedCaseField(deadline.label, value: deadline.value, emphasized: true)
                }
            }
            stackedCaseField("coverage.absent", value: model.coverage.memberName(item.absentUserId))
            if showsReason, let administration = item.administration {
                let reasonLabel: LocalizedStringResource = [.failed, .cancelled].contains(item.status)
                    ? "coverage.absence_reason" : "coverage.reason"
                stackedCaseField(reasonLabel, value: administration.reason)
            }
        }
    }

    private func stackedCaseField(
        _ label: LocalizedStringResource,
        value: String,
        emphasized: Bool = false
    ) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(label)
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
            Text(value)
                .font(emphasized ? tokens.typography.body.weight(.semibold) : tokens.typography.body)
        }
        .fixedSize(horizontal: false, vertical: true)
        .accessibilityElement(children: .combine)
    }

    private func caseField(_ key: String, value: String) -> some View {
        LabeledContent {
            Text(value).foregroundStyle(tokens.colors.textSecondary)
        } label: {
            Text(CoverageCopy.text(key))
        }
    }

    private func caseHeading(_ item: ShiftCoverageSnapshot.Case, emphasizesStatus: Bool) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(CoverageCopy.text(item.type.rawValue))
                .font(tokens.typography.titleCard)
                .accessibilityAddTraits(.isHeader)
            Text(CoverageCopy.shiftDate(item.scheduledAtMillis))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
            Text(model.coverage.statusLabel(for: item))
                .font(emphasizesStatus ? tokens.typography.body.weight(.semibold) : tokens.typography.label)
                .accessibilityIdentifier("coverage.status")
        }
        .foregroundStyle(tokens.colors.textPrimary)
        .fixedSize(horizontal: false, vertical: true)
    }

    private func actionHelpMessage(
        _ action: ShiftCoverageCommand.Action,
        item: ShiftCoverageSnapshot.Case
    ) -> LocalizedStringResource? {
        switch (item.selectionPhase, action) {
        case (_, .resumeAdmin): "coverage.resume_admin_help"
        case (.adminRequired, .offerAdmin): "coverage.offer_admin_help"
        case (.draw, .offerNext): "coverage.offer_next_draw_help"
        case (.volunteers, .offerNext):
            item.phaseClosesAtMillis != nil
                ? "coverage.offer_next_volunteer_timed_help" : "coverage.offer_next_volunteer_fifo_help"
        default: nil
        }
    }

    private func actionHelp(_ message: LocalizedStringResource) -> some View {
        Text(message)
            .font(tokens.typography.bodySecondary)
            .foregroundStyle(tokens.colors.textSecondary)
            .multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, tokens.spacing.sm)
            .frame(maxWidth: .infinity)
    }

    private func actionButton(
        _ action: ShiftCoverageCommand.Action,
        primary: ShiftCoverageCommand.Action?,
        item: ShiftCoverageSnapshot.Case,
        compact: Bool,
        usesCenteredLayout: Bool
    ) -> some View {
        let titleKey = "coverage.action_\(action.rawValue)"
        let standardPadding = usesCenteredLayout ? tokens.spacing.sm : 0
        return reguertaButton(
            LocalizedStringKey(titleKey),
            variant: actionVariant(action, primary: primary),
            isEnabled: !model.coverage.isDetailActionBlocked(for: item.caseId),
            fullWidth: !compact,
            horizontalContentPadding: compact ? tokens.spacing.lg : standardPadding,
            cornerRadius: usesCenteredLayout && dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
            accessibilityIdentifier: "coverage.action.\(action.rawValue)"
        ) {
            model.present(action, item: item)
        }
        .multilineTextAlignment(usesCenteredLayout ? .center : .leading)
        .frame(maxWidth: compact ? .infinity : nil)
        .accessibilityFocused($focusedAction, equals: action)
    }

    private func actionVariant(
        _ action: ShiftCoverageCommand.Action,
        primary: ShiftCoverageCommand.Action?
    ) -> ReguertaButtonVariant {
        switch action {
        case .cancel, .fail: .destructive
        case .decline, .withdrawVolunteer: .secondary
        default: action == primary ? .primary : .secondary
        }
    }
}

private extension CoverageCaseDetailView {
    @ViewBuilder
    func deadlineRow(_ deadline: CoverageCopy.CaseDeadline, usesHistoricalDeadline: Bool) -> some View {
        if usesHistoricalDeadline || deadline.isClosedVolunteering {
            let label = usesHistoricalDeadline ? "coverage.volunteering_closed" : deadline.label
            stackedCaseField(label, value: deadline.value)
                .foregroundStyle(tokens.colors.textSecondary)
        } else {
            LabeledContent {
                Text(deadline.value)
                    .foregroundStyle(tokens.colors.textSecondary)
            } label: {
                Text(deadline.label)
            }
        }
    }

    func coverageMemberPanel(_ memberId: String, status: ShiftCoverageSnapshot.Status) -> some View {
        let label: LocalizedStringResource = status == .failed ? "coverage.assigned_member" : "coverage.replacement"
        return detailPanel {
            stackedCaseField(label, value: model.coverage.memberName(memberId), emphasized: true)
        }
    }
}

#if DEBUG
#Preview("Ensayo local", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    NavigationStack { CoverageCaseDetailView(model: model, caseId: "preview-case") }
        .task { await model.coverage.refresh() }
}
#endif
