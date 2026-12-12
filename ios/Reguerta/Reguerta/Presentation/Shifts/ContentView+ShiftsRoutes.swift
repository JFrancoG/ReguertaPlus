import SwiftUI

@MainActor
private func shiftsSectionHeading(_ title: Text, tokens: ReguertaDesignTokens) -> some View {
    title
        .font(tokens.typography.titleCard)
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity, alignment: .center)
        .accessibilityAddTraits(.isHeader)
}

private struct IncomingShiftSwapOption: Identifiable {
    let request: ShiftSwapRequest
    let candidate: ShiftSwapCandidate

    var id: String {
        "\(request.id):\(candidate.userId):\(candidate.shiftId)"
    }
}

struct ShiftsRouteView: View {
    @Environment(\.scenePhase) private var scenePhase
    let tokens: ReguertaDesignTokens
    let viewModel: ShiftsFeatureViewModel
    var onOpenCoverage: () -> Void = {}
    let onStartSwapRequestForShift: (String) -> Void
    let onRespondToSwap: (String, String, ShiftSwapResponseStatus) -> Void
    let onConfirmSwap: (String, ShiftSwapCandidate) -> Void
    let onCancelSwap: (String) -> Void
    private var shiftSwapCopy: ShiftSwapCopy {
        .localized
    }

    var body: some View {
        let activity = viewModel.shiftSwapActivityBeforeDeadlines
        ScrollView(.vertical, showsIndicators: true) {
            VStack(alignment: .leading, spacing: tokens.spacing.lg) {
                if viewModel.coverage.isEnabled {
                    reguertaButton("coverage.title", variant: .secondary, fullWidth: true, action: onOpenCoverage)
                        .accessibilityIdentifier("shifts.coverage")
                }
                if activity.incoming.isEmpty && activity.availableResponses.isEmpty {
                    shiftSwapRequestsSection(activity)
                } else {
                    let currentSecond = Date(timeIntervalSince1970: Date.now.timeIntervalSince1970.rounded(.down))
                    TimelineView(.periodic(from: currentSecond, by: 1)) { _ in
                        shiftSwapRequestsSection(viewModel.applyingShiftSwapDeadlines(to: activity))
                    }
                }
                if !viewModel.shiftsFeed.isEmpty {
                    MyNextShiftsSectionView(tokens: tokens, viewModel: viewModel)
                }

                ShiftBoardSectionView(
                    tokens: tokens,
                    viewModel: viewModel,
                    shiftSwapCopy: shiftSwapCopy,
                    onStartSwapRequestForShift: onStartSwapRequestForShift
                )
            }
            .frame(maxWidth: .infinity, alignment: .topLeading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .task { await viewModel.coverage.refreshAccess() }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            viewModel.recomputeNextShifts()
        }
    }

    @ViewBuilder private func shiftSwapRequestsSection(_ activity: VisibleShiftSwapActivity) -> some View {
        if activity.hasCardContent {
            ShiftSwapRequestsSectionView(
                tokens: tokens,
                viewModel: viewModel,
                shiftSwapCopy: shiftSwapCopy,
                onRespondToSwap: onRespondToSwap,
                onConfirmSwap: onConfirmSwap,
                onCancelSwap: onCancelSwap,
                activity: activity
            )
        }
    }
}

private struct MyNextShiftsSectionView: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let tokens: ReguertaDesignTokens
    let viewModel: ShiftsFeatureViewModel

    private func localizedKey(_ key: String) -> LocalizedStringKey { LocalizedStringKey(key) }

    var body: some View {
        VStack(alignment: .center, spacing: tokens.spacing.sm) {
            shiftsSectionHeading(Text(localizedKey(AccessL10nKey.shiftsNextTitle)), tokens: tokens)

            reguertaCard {
                VStack(alignment: .center, spacing: tokens.spacing.sm) {
                    nextShiftRow(titleKey: AccessL10nKey.shiftsTypeDelivery) {
                        VStack(
                            alignment: dynamicTypeSize.isAccessibilitySize ? .leading : .center,
                            spacing: tokens.spacing.sm
                        ) {
                            nextDateLine(
                                titleKey: AccessL10nKey.shiftsNextDeliveryHelper,
                                value: dateLabel(viewModel.nextDeliveryHelperShift),
                                prominent: false
                            )
                            nextDateLine(
                                titleKey: AccessL10nKey.shiftsNextDeliveryLead,
                                value: dateLabel(viewModel.nextDeliveryLeadShift),
                                prominent: true
                            )
                        }
                    }
                    Divider()
                        .overlay(tokens.colors.borderSubtle.opacity(0.65))
                    nextShiftRow(titleKey: AccessL10nKey.shiftsTypeMarket) {
                        Text(dateLabel(viewModel.nextMarketAssignedShift))
                            .font(tokens.typography.bodySecondary)
                            .fontWeight(.regular)
                            .foregroundStyle(tokens.colors.textPrimary)
                            .multilineTextAlignment(nextShiftTextAlignment)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
            .accessibilityElement(children: .combine)
        }
        .frame(maxWidth: .infinity, alignment: .center)
    }

    private func nextShiftRow<Content: View>(
        titleKey: String,
        @ViewBuilder content: () -> Content
    ) -> some View {
        let usesStackedLayout = ShiftsAdaptiveLayoutContract.usesStackedNextShiftSummary(
            isAccessibilitySize: dynamicTypeSize.isAccessibilitySize
        )
        let layout = usesStackedLayout
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: tokens.spacing.sm))
            : AnyLayout(HStackLayout(alignment: .center, spacing: tokens.spacing.lg))

        return layout {
            Text(localizedKey(titleKey))
                .font(tokens.typography.body.weight(.semibold))
                .foregroundStyle(tokens.colors.actionPrimary)
                .multilineTextAlignment(nextShiftTextAlignment)
                .frame(
                    width: ShiftsAdaptiveLayoutContract.nextShiftTitleWidth(
                        isAccessibilitySize: dynamicTypeSize.isAccessibilitySize
                    ),
                    alignment: usesStackedLayout ? .leading : .center
                )
                .frame(maxWidth: usesStackedLayout ? .infinity : nil, alignment: .leading)

            content()
                .frame(maxWidth: .infinity, alignment: usesStackedLayout ? .leading : .center)
        }
        .frame(maxWidth: .infinity, alignment: usesStackedLayout ? .leading : .center)
    }

    private func nextDateLine(titleKey: String, value: String, prominent: Bool) -> some View {
        Text(l10n(AccessL10nKey.shiftsNextRoleAssignment, l10n(titleKey), value))
            .font(prominent ? tokens.typography.body : tokens.typography.bodySecondary)
            .fontWeight(.regular)
            .foregroundStyle(tokens.colors.textPrimary)
            .multilineTextAlignment(nextShiftTextAlignment)
            .fixedSize(horizontal: false, vertical: true)
    }

    private var nextShiftTextAlignment: TextAlignment {
        dynamicTypeSize.isAccessibilitySize ? .leading : .center
    }

    private func dateLabel(_ shift: ShiftAssignment?) -> String {
        shift.map(viewModel.localizedEffectiveShortDateOnly) ?? l10n(AccessL10nKey.shiftsNextPending)
    }
}

private struct ShiftBoardSectionView: View {
    let tokens: ReguertaDesignTokens
    let viewModel: ShiftsFeatureViewModel
    let shiftSwapCopy: ShiftSwapCopy
    let onStartSwapRequestForShift: (String) -> Void

    private func localizedKey(_ key: String) -> LocalizedStringKey { LocalizedStringKey(key) }

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.md) {
            Picker("", selection: selectedShiftSegmentBinding) {
                ForEach(ShiftBoardSegment.allCases, id: \.self) { segment in
                    Text(localizedKey(segment.titleKey)).tag(segment)
                }
            }
            .pickerStyle(.segmented)
            .accessibilityLabel(localizedKey(AccessL10nKey.shifts))

            if viewModel.isLoadingShifts {
                let messageKey = viewModel.shiftsFeed.isEmpty
                    ? AccessL10nKey.shiftsLoading : AccessL10nKey.shiftsRefreshing
                reguertaCard {
                    Text(localizedKey(messageKey))
                        .font(tokens.typography.bodySecondary)
                }
            } else if let failure = viewModel.shiftsLoadFailure {
                let requestIDs = failure.acknowledgedRequestIDs
                let acknowledgedActionTitleKey: String? = if requestIDs.isEmpty {
                    nil
                } else if requestIDs.contains(where: { viewModel.shiftSwapAcknowledgements[$0] == .cancel }) {
                    "coverage.status_cancelled"
                } else {
                    AccessL10nKey.shiftSwapRequestResponseRecordedTitle
                }
                ShiftBoardLoadFailureCard(
                    showsPreviouslyLoadedShifts: !viewModel.visibleShifts.isEmpty,
                    acknowledgedActionTitleKey: acknowledgedActionTitleKey
                ) {
                    guard viewModel.hasShiftsLoadFailure, !viewModel.isLoadingShifts else { return }
                    viewModel.requestShiftBoardRefresh()
                }
            }
            if !viewModel.visibleShifts.isEmpty {
                boardScroll
            } else if !viewModel.isLoadingShifts && !viewModel.hasShiftsLoadFailure {
                reguertaCard {
                    Text(localizedKey(emptyMessageKey))
                        .font(tokens.typography.bodySecondary)
                        .foregroundStyle(tokens.colors.textSecondary)
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }

    private var emptyMessageKey: String {
        switch viewModel.selectedShiftSegment {
        case .delivery: AccessL10nKey.shiftsEmptyDelivery
        case .market: AccessL10nKey.shiftsEmptyMarket
        }
    }

    private var boardScroll: some View {
        ScrollViewReader { proxy in
            ScrollView(.vertical, showsIndicators: true) {
                LazyVStack(alignment: .leading, spacing: tokens.spacing.sm) {
                    ForEach(viewModel.visibleShifts) { shift in
                            ShiftBoardCardView(
                                tokens: tokens,
                                viewModel: viewModel,
                                shift: shift,
                                shiftSwapCopy: shiftSwapCopy,
                                isHighlighted: viewModel.selectedBoardWindow.highlights(shift),
                                onStartSwapRequestForShift: onStartSwapRequestForShift
                            )
                        .id(shift.id)
                    }
                }
                .padding(.bottom, tokens.spacing.sm)
            }
            .scrollDismissesKeyboard(.interactively)
            .onAppear {
                scrollToTarget(proxy)
            }
            .onChange(of: viewModel.selectedShiftSegment) {
                scrollToTarget(proxy)
            }
            .onChange(of: viewModel.selectedBoardWindow.targetShiftId) {
                scrollToTarget(proxy)
            }
            .onChange(of: viewModel.visibleShiftIdsSignature) {
                scrollToTarget(proxy)
            }
        }
    }

    private func scrollToTarget(_ proxy: ScrollViewProxy) {
        guard let targetShiftId = viewModel.selectedBoardWindow.targetShiftId else { return }
        proxy.scrollTo(targetShiftId, anchor: .top)
    }

    private var selectedShiftSegmentBinding: Binding<ShiftBoardSegment> {
        Binding(
            get: { viewModel.selectedShiftSegment },
            set: { viewModel.selectedShiftSegment = $0 }
        )
    }
}

private struct ShiftSwapRequestsSectionView: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @ScaledMetric(relativeTo: .body) private var requesterActionWidth: CGFloat = 140

    let tokens: ReguertaDesignTokens
    let viewModel: ShiftsFeatureViewModel
    let shiftSwapCopy: ShiftSwapCopy
    let onRespondToSwap: (String, String, ShiftSwapResponseStatus) -> Void
    let onConfirmSwap: (String, ShiftSwapCandidate) -> Void
    let onCancelSwap: (String) -> Void
    let activity: VisibleShiftSwapActivity
    private var incomingOptions: [IncomingShiftSwapOption] {
        activity.incoming.map { request, candidate in
            IncomingShiftSwapOption(request: request, candidate: candidate)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.md) {
            shiftsSectionHeading(Text(shiftSwapCopy.requestsTitle), tokens: tokens)
            Text(shiftSwapCopy.requestsSubtitle)
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
            incomingSection
            availableResponsesSection
            outgoingSection
            historySection
        }
    }

    private var incomingSection: some View {
        ShiftSwapRequestCategory(
            title: shiftSwapCopy.incoming,
            items: incomingOptions,
            id: \.id,
            regularCardWidth: 240
        ) { option in
            incomingRow(option.request, candidate: option.candidate)
        }
    }

    private func incomingRow(_ request: ShiftSwapRequest, candidate: ShiftSwapCandidate) -> some View {
        let requestedShift = viewModel.shiftsFeed.first(where: { $0.id == request.requestedShiftId })
        let candidateShift = viewModel.shiftsFeed.first(where: { $0.id == candidate.shiftId })
        return VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(viewModel.displayNameForSwap(request.requesterUserId))
                .font(tokens.typography.body.weight(.semibold))
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
            Text(
                shiftSwapCopy.requesterShift(
                    requestedShift.map { viewModel.shiftSwapDisplayLabel($0, memberId: request.requesterUserId) } ??
                        request.requestedShiftId
                )
            )
                .font(tokens.typography.label)
            Text(
                shiftSwapCopy.offerShift(
                    candidateShift.map { viewModel.shiftSwapDisplayLabel($0, memberId: candidate.userId) } ??
                        candidate.shiftId
                )
            )
                .font(tokens.typography.label)
            Text(shiftSwapCopy.reason(request.reason.isEmpty ? shiftSwapCopy.noReason : request.reason))
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
            incomingResponseActions(request, candidate: candidate)
        }
    }

    private func incomingResponseActions(_ request: ShiftSwapRequest, candidate: ShiftSwapCandidate) -> some View {
        ShiftSwapIncomingActions(
            canRespond: viewModel.canSubmitShiftSwapRequestMutation(for: request.id),
            sendingResponse: viewModel.sendingShiftSwapResponse(requestId: request.id, candidate: candidate),
            acceptTitle: shiftSwapCopy.acceptShort,
            rejectTitle: shiftSwapCopy.rejectShort
        ) {
            onRespondToSwap(request.id, candidate.shiftId, .available)
        } onReject: {
            onRespondToSwap(request.id, candidate.shiftId, .unavailable)
        }
    }

    private var availableResponsesSection: some View {
        ShiftSwapRequestCategory(
            title: shiftSwapCopy.responses,
            items: activity.availableResponses,
            id: \.id,
            regularCardWidth: 240
        ) { item in
            let request = item.request
            let candidate = item.candidate
            let requestedShift = viewModel.shiftsFeed.first(where: { $0.id == request.requestedShiftId })
            let candidateShift = viewModel.shiftsFeed.first(where: { $0.id == candidate.shiftId })
            let isConfirming = viewModel.isConfirmingShiftSwap(requestId: request.id, candidate: candidate)
            let confirmTitleKey = isConfirming
                ? AccessL10nKey.shiftSwapRequestActionConfirming : AccessL10nKey.commonActionConfirm
            let confirmAccessibilityLabel = isConfirming
                ? l10n(AccessL10nKey.shiftSwapRequestActionConfirmingChange) : shiftSwapCopy.confirm
            let confirmHorizontalPadding = isConfirming ? tokens.spacing.xs : tokens.spacing.md

            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                Text(viewModel.displayNameForSwap(candidate.userId))
                    .font(tokens.typography.body.weight(.semibold))
                Text(
                    shiftSwapCopy.confirmBeforeAfter(
                        requestedShift.map {
                            viewModel.shiftSwapDisplayLabel($0, memberId: request.requesterUserId)
                        } ?? request.requestedShiftId,
                        candidateShift.map {
                            viewModel.shiftSwapDisplayLabel($0, memberId: candidate.userId)
                        } ?? candidate.shiftId
                    )
                )
                .font(tokens.typography.label)
                .fixedSize(horizontal: false, vertical: true)
                reguertaButton(
                    LocalizedStringKey(confirmTitleKey),
                    isEnabled: viewModel.canSubmitShiftSwapRequestMutation(for: request.id),
                    horizontalContentPadding: confirmHorizontalPadding,
                    cornerRadius: isConfirming && dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
                    disabledBackgroundColor: isConfirming ? tokens.colors.disabledActionBackground : nil
                ) {
                    onConfirmSwap(request.id, candidate)
                }
                .accessibilityLabel(Text(confirmAccessibilityLabel))
                .multilineTextAlignment(.center)
                .frame(maxWidth: requesterActionWidth)
                .frame(maxWidth: .infinity)
            }
        }
    }

    private var outgoingSection: some View {
        ShiftSwapRequestCategory(
            title: shiftSwapCopy.outgoing,
            items: activity.outgoing,
            id: \.id,
            equalizesCardHeights: true
        ) { request in
            let shift = viewModel.shiftsFeed.first(where: { $0.id == request.requestedShiftId })
            let shiftLabel = shift.map { viewModel.shiftSwapDisplayLabel($0, memberId: request.requesterUserId) }
            let isCancelling = viewModel.cancellingShiftSwapRequestID == request.id
            let cancelTitleKey = isCancelling
                ? AccessL10nKey.shiftSwapRequestActionCancelling : AccessL10nKey.commonActionCancel
            let cancelFormatKey = isCancelling
                ? AccessL10nKey.shiftSwapRequestFormatCancelling : AccessL10nKey.shiftSwapRequestFormatCancel
            let cancelAccessibilityLabel = shiftLabel.map {
                l10n(cancelFormatKey, $0)
            } ?? (isCancelling ? l10n(cancelTitleKey) : shiftSwapCopy.cancel)
            let cancelHorizontalPadding = isCancelling && dynamicTypeSize.isAccessibilitySize
                ? tokens.spacing.xs : tokens.spacing.md
            let statusBeforeStart = shiftSwapCopy.outgoingStatus(
                request, viewModel.awaitsEligibleShiftSwapResponse(for: request)
            )
            let currentSecond = Date(timeIntervalSince1970: Date.now.timeIntervalSince1970.rounded(.down))

            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                Text(shiftLabel ?? request.requestedShiftId)
                    .font(tokens.typography.body.weight(.semibold))
                TimelineView(.periodic(from: currentSecond, by: 1)) { _ in
                    let status = viewModel.showsRequestedShiftPassedStatus(for: request)
                        ? l10n(AccessL10nKey.shiftSwapRequestedShiftPassedTitle) : statusBeforeStart
                    Text(status)
                        .font(tokens.typography.label)
                        .foregroundStyle(tokens.colors.textSecondary)
                }
                .frame(maxHeight: activity.outgoing.count > 1 ? .infinity : nil, alignment: .topLeading)
                reguertaButton(
                    LocalizedStringKey(cancelTitleKey),
                    variant: .secondary,
                    isEnabled: viewModel.canSubmitShiftSwapRequestMutation(for: request.id),
                    horizontalContentPadding: cancelHorizontalPadding,
                    cornerRadius: dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
                    disabledBackgroundColor: tokens.colors.disabledActionBackground
                ) {
                    onCancelSwap(request.id)
                }
                .accessibilityLabel(Text(cancelAccessibilityLabel))
                .multilineTextAlignment(.center)
                .frame(maxWidth: requesterActionWidth)
                .frame(maxWidth: .infinity)
            }
        }
    }

    private var historySection: some View {
        ShiftSwapRequestCategory(title: shiftSwapCopy.history, items: activity.historyCards, id: \.id) { request in
            let shift = viewModel.shiftsFeed.first(where: { $0.id == request.requestedShiftId })
            let requesterName = viewModel.displayNameForSwap(request.requesterUserId)
            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                Text(
                    shift.map { viewModel.shiftSwapDisplayLabel($0, memberId: request.requesterUserId) } ??
                        request.requestedShiftId
                )
                    .font(tokens.typography.body.weight(.semibold))
                Text(shiftSwapCopy.requestedBy(requesterName))
                    .font(tokens.typography.label)
                Text(shiftSwapCopy.reason(request.reason.isEmpty ? shiftSwapCopy.noReason : request.reason))
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.textSecondary)
                Text(viewModel.shiftSwapStatusLabel(request.status))
                    .font(tokens.typography.label)
                    .foregroundStyle(tokens.colors.actionPrimary)

            }
        }
    }

}
