import SwiftUI

struct CoverageFeedbackSection: View {
    enum ReadRetry {
        case overview(() -> Void)
        case administration(() -> Void)
    }

    private struct RecoveryCard {
        let title: LocalizedStringKey
        var subtitle: LocalizedStringKey?
        let actionTitle: LocalizedStringKey
        let actionID: String
        let action: () -> Void
    }

    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    let model: ShiftCoverageViewModel
    var retryRead: ReadRetry?
    var canRetryRead = true
    var readRetryWidth: CGFloat?

    var body: some View {
        let recovery = recoveryCard
        let isOverview = switch retryRead {
        case .overview: true
        default: false
        }
        if model.isBusy || model.hasPendingCommand || model.failure != nil || model.acceptanceRejectedBySession {
            Section {
                if isOverview, model.isLoadingEmptyOverview {
                    overviewLoading
                } else if model.isBusy {
                    ProgressView(CoverageCopy.text("loading"))
                } else if model.acceptanceRejectedBySession {
                    submissionFeedback
                } else if let recovery {
                    let card = feedbackCard(
                        recovery.title,
                        subtitle: recovery.subtitle,
                        identifier: "coverage.failure",
                        spacing: tokens.spacing.xxl
                    ) {
                        feedbackButton(
                            recovery.actionTitle,
                            identifier: recovery.actionID,
                            isEnabled: canRetryRead,
                            fixedWidth: readRetryWidth,
                            expandsForAccessibility: !isOverview,
                            action: recovery.action
                        )
                        .fixedSize(horizontal: false, vertical: true)
                    }
                    if isOverview {
                        card.listRowInsets(.horizontal, 0)
                    } else {
                        card
                    }
                } else {
                    if let failure = model.failure,
                       !model.hasPendingCommand || (failure != .unavailable && failure != .invalidResponse) {
                        Text(CoverageCopy.failure(failure)).accessibilityIdentifier("coverage.failure")
                    }
                    if model.hasPendingCommand {
                        submissionFeedback
                    }
                }
            }
            .font(tokens.typography.body)
            .foregroundStyle(tokens.colors.textPrimary)
            .listRowBackground(isOverview && recovery != nil ? Color.clear : tokens.colors.surfaceSecondary)
        }
    }

    private var recoveryCard: RecoveryCard? {
        switch (retryRead, model.administrationConflict) {
        case (.overview(let retry), _) where model.canRetryOverviewRead:
            RecoveryCard(
                title: "coverage.overview_load_failure_title",
                actionTitle: "coverage.retry",
                actionID: "coverage.retryOverview",
                action: retry
            )
        case (.administration(let retry), _) where model.canRetryAdministrationRead:
            RecoveryCard(
                title: "coverage.administration_load_failure_title",
                actionTitle: "coverage.retry",
                actionID: "coverage.admin.retry",
                action: retry
            )
        case (.administration(let refresh), let conflict?):
            RecoveryCard(
                title: conflict == .membership
                    ? "coverage.admin_membership_conflict_title" : "coverage.admin_spacing_conflict_title",
                actionTitle: "coverage.refresh",
                actionID: conflict == .membership
                    ? "coverage.admin.refreshMembership" : "coverage.admin.refreshSpacing",
                action: refresh
            )
        case (.administration(let refresh), _) where model.canRefreshAuthorizedSpacingReadback:
            RecoveryCard(
                title: "coverage.admin_spacing_authorized_title",
                subtitle: "coverage.admin_spacing_refresh_failure",
                actionTitle: "coverage.refresh",
                actionID: "coverage.admin.refreshAuthorizedSpacing",
                action: refresh
            )
        default:
            nil
        }
    }

    private var overviewLoading: some View {
        let message = CoverageCopy.text("loading")
        return VStack(spacing: tokens.spacing.sm) {
            ProgressView()
                .tint(tokens.colors.actionPrimary)
            Text(message)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity)
        .accessibilityRepresentation {
            ProgressView(message)
        }
    }

    private var submissionFeedback: some View {
        let acceptanceRejected = model.acceptanceRejectedBySession
        let usesAdministrationWidth = switch retryRead {
        case .administration: model.pendingAdministrationCommand != nil
        default: false
        }
        let title: LocalizedStringKey = acceptanceRejected
            ? "coverage.acceptance_rejected_title" : "coverage.uncertain_title"
        let message: LocalizedStringKey = acceptanceRejected
            ? "coverage.acceptance_rejected_sign_in" : "coverage.uncertain"
        return feedbackCard(title, identifier: acceptanceRejected ? "coverage.acceptanceRejected" : nil) {
            Text(message)
                .fixedSize(horizontal: false, vertical: true)
            if !acceptanceRejected {
                feedbackButton(
                    identifier: "coverage.retry",
                    fixedWidth: usesAdministrationWidth ? readRetryWidth : nil,
                    expandsForAccessibility: usesAdministrationWidth
                ) {
                    Task { await model.retryPending() }
                }
            }
        }
    }

    private func feedbackCard<Content: View>(
        _ title: LocalizedStringKey,
        subtitle: LocalizedStringKey? = nil,
        identifier: String?,
        spacing: CGFloat? = nil,
        @ViewBuilder content: () -> Content
    ) -> some View {
        VStack(alignment: .leading, spacing: spacing ?? tokens.spacing.sm) {
            VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                Text(title)
                    .font(tokens.typography.titleCard)
                    .accessibilityAddTraits(.isHeader)
                    .accessibilityIdentifier(identifier ?? "", isEnabled: identifier != nil)
                    .fixedSize(horizontal: false, vertical: true)
                if let subtitle {
                    Text(subtitle)
                        .font(tokens.typography.bodySecondary)
                        .foregroundStyle(tokens.colors.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            content()
        }
    }

    private func feedbackButton(
        _ title: LocalizedStringKey = "coverage.retry",
        identifier: String,
        isEnabled: Bool = true,
        fixedWidth: CGFloat? = nil,
        expandsForAccessibility: Bool = false,
        action: @escaping () -> Void
    ) -> some View {
        let expands = expandsForAccessibility && dynamicTypeSize.isAccessibilitySize
        let fullWidth = fixedWidth != nil || expands
        return reguertaButton(
            title,
            isEnabled: isEnabled,
            fullWidth: fullWidth,
            fixedWidth: expands ? nil : fixedWidth,
            horizontalContentPadding: fullWidth ? tokens.spacing.sm : tokens.spacing.lg,
            cornerRadius: fullWidth && dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil,
            accessibilityIdentifier: identifier,
            action: action
        )
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
    }
}

#if DEBUG
#Preview("Envío sin confirmar", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var route = CoveragePreviewAccess.model().route
    List { CoverageFeedbackSection(model: route.coverage) }
        .task {
            await route.coverage.refresh()
            guard let item = route.coverage.snapshot?.cases.first else { return }
            route.present(.accept, item: item)
            await route.confirmDraft()
        }
}
#endif
