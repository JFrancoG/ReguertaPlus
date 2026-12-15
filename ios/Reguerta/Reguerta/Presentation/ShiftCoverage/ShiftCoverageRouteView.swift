import SwiftUI

extension EnvironmentValues {
    @Entry var reguertaCoverageViewportWidth: CGFloat?
}

struct ShiftCoverageRouteView: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.reguertaCoverageViewportWidth) private var viewportWidth
    @State private var measuredViewportWidth: CGFloat?
    @Bindable var model: CoverageRouteViewModel
    var rehearsal: CoverageRehearsalViewModel?
    var rehearsalNote: String?

    var body: some View {
        NavigationStack(path: $model.casePath) {
            List {
                if let rehearsalNote {
                    Section {
                        Text(rehearsalNote)
                            .font(tokens.typography.body)
                    } header: {
                        Text(CoverageCopy.text("rehearsal"))
                            .font(tokens.typography.label)
                            .foregroundStyle(tokens.colors.textSecondary)
                            .textCase(nil)
                    }
                    .foregroundStyle(tokens.colors.textPrimary)
                    .listRowBackground(tokens.colors.surfaceSecondary)
                }
                if !model.hasCurrentSession {
                    if model.coverage.acceptanceRejectedBySession {
                        CoverageFeedbackSection(model: model.coverage)
                    } else if let failure = model.coverage.failure {
                        Text(CoverageCopy.failure(failure))
                            .font(tokens.typography.body)
                            .foregroundStyle(tokens.colors.textPrimary)
                            .listRowBackground(tokens.colors.surfaceSecondary)
                    }
                    if let rehearsal {
                        CoverageLoginSection(model: rehearsal)
                    } else if model.coverage.failure == nil, !model.coverage.acceptanceRejectedBySession {
                        Text(CoverageCopy.text("access_disabled"))
                            .font(tokens.typography.body)
                            .foregroundStyle(tokens.colors.textPrimary)
                            .listRowBackground(tokens.colors.surfaceSecondary)
                    }
                } else {
                    CoverageFeedbackSection(
                        model: model.coverage,
                        retryRead: .overview { Task { await model.retryOverviewRead() } },
                        canRetryRead: model.canRefresh,
                        readRetryWidth: (viewportWidth ?? measuredViewportWidth).map { $0 / 2 }
                    )
                    if let snapshot = model.coverage.snapshot {
                        caseActionsSection
                        casesSection(snapshot)
                        notificationsSection(snapshot)
                        CoverageAccountingSection(snapshot: snapshot)
                    }
                }
            }
            .reguertaCoverageScrollSurface(tokens: tokens)
            .onGeometryChange(
                for: CGFloat.self,
                of: { $0.size.width },
                action: { width in
                    if viewportWidth == nil {
                        measuredViewportWidth = width > 0 ? width : nil
                    }
                }
            )
            .contentMargins(.top, rehearsal == nil ? tokens.spacing.sm : nil, for: .scrollContent)
            .safeAreaInset(edge: .top, spacing: rehearsal == nil ? 0 : tokens.spacing.sm) {
                if rehearsal != nil {
                    coverageScreenHeading(tokens: tokens)
                }
            }
            .navigationDestination(for: String.self) { caseId in
                CoverageCaseDetailView(model: model, caseId: caseId)
            }
            .navigationDestination(isPresented: $model.showsAdministration) {
                CoverageAdministrationView(model: model)
                    .toolbar(.visible, for: .navigationBar)
            }
            .onChange(of: model.readyPushEventID, initial: true) { Task { await model.openPendingPush() } }
            .onChange(of: model.casePath) { Task { await model.reloadOverviewAfterNavigation() } }
            .onChange(of: model.coverage.session) {
                model.casePath = []
                model.clearAdministrationPresentation()
            }
            .toolbar(rehearsal == nil ? .hidden : .visible, for: .navigationBar)
            .toolbar {
                if let rehearsal, model.casePath.isEmpty, !model.showsAdministration {
                    if model.hasCurrentSession {
                        ToolbarItem(placement: .topBarLeading) {
                            Button(action: rehearsal.signOut) {
                                Label("coverage.rehearsal_back", systemImage: "chevron.backward")
                                    .labelStyle(.iconOnly)
                            }
                            .accessibilityIdentifier("coverage.signOut")
                        }
                    }
                    ToolbarItem(placement: .topBarTrailing) {
                        coverageRefreshButton(model: model)
                    }
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .sheet(item: commandSheetDraft) { draft in
                if draft.action == .fail || draft.action == .resumeAdmin || draft.usesDeadlineMinutes {
                    CoverageCommandFormSheet(model: model, draft: draft)
                } else {
                    CoverageCommandSheet(model: model, draft: draft)
                }
            }
        }
        .task {
            if rehearsal == nil {
                await model.prepareRoute()
            }
        }
        .coverageNoticeOpenFailureDialog(model: model, isActive: rehearsal != nil)
    }

    private var commandSheetDraft: Binding<CoverageCommandDraft?> {
        Binding {
            model.draft?.action.confirmationDialogNoteKey == nil ? model.draft : nil
        } set: { draft in
            if model.draft?.action.confirmationDialogNoteKey == nil {
                model.draft = draft
            }
        }
    }

    private func casesSection(_ snapshot: ShiftCoverageSnapshot) -> some View {
        Section {
            if snapshot.cases.isEmpty {
                emptyOverviewRow("empty")
            }
            ForEach(snapshot.cases) { item in
                NavigationLink(value: item.caseId) {
                    VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                        Text(CoverageCopy.text(item.type.rawValue))
                            .font(tokens.typography.titleCard)
                        Text(CoverageCopy.shiftDate(item.scheduledAtMillis))
                            .font(tokens.typography.bodySecondary)
                            .foregroundStyle(tokens.colors.textSecondary)
                        caseStatusLabel(item)
                            .font(tokens.typography.label)
                        let absentMember = model.coverage.memberName(item.absentUserId)
                        Text("coverage.absent_named \(absentMember)")
                            .font(tokens.typography.body)
                    }
                    .foregroundStyle(tokens.colors.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                }
                .accessibilityIdentifier("coverage.case.\(item.caseId)")
                .disabled(model.coverage.isBusy)
                .listRowBackground(tokens.colors.surfaceSecondary)
            }
        } header: {
            Text(CoverageCopy.text("cases"))
                .font(tokens.typography.titleSection)
                .foregroundStyle(tokens.colors.textPrimary)
                .textCase(nil)
        }
    }

    @ViewBuilder
    private func caseStatusLabel(_ item: ShiftCoverageSnapshot.Case) -> some View {
        if item.status == .offered, item.offer != nil {
            TimelineView(.periodic(from: .now, by: 1)) { _ in
                Text(model.coverage.statusLabel(for: item))
            }
        } else {
            Text(model.coverage.statusLabel(for: item))
        }
    }

    @ViewBuilder
    private var caseActionsSection: some View {
        let showsAbsenceAction = !model.coverage.hasPendingCommand
        let showsAdministration = model.coverage.snapshot?.isAdmin == true
        if showsAbsenceAction || showsAdministration {
            Section {
                VStack(spacing: tokens.spacing.sm) {
                    if showsAbsenceAction {
                        reguertaButton(
                            "coverage.action_open",
                            isEnabled: model.canOpen,
                            accessibilityIdentifier: "coverage.open"
                        ) {
                            model.present(.open)
                        }
                    }
                    if showsAdministration {
                        reguertaButton(
                            "coverage.admin_title",
                            variant: .secondary,
                            isEnabled: model.canAdminister,
                            accessibilityIdentifier: "coverage.administration"
                        ) {
                            model.openAdministration()
                        }
                    }
                }
                .listRowBackground(Color.clear)
            }
        }
    }

    private func notificationsSection(_ snapshot: ShiftCoverageSnapshot) -> some View {
        Section {
            if snapshot.notifications?.isEmpty != false {
                emptyOverviewRow("no_notifications")
            }
            ForEach(snapshot.notifications ?? []) { notification in
                Button {
                    Task { await model.openListedNotification(notification.eventId) }
                } label: {
                    let content = VStack(alignment: .leading, spacing: tokens.spacing.xs) {
                        notificationTitle(expiresAtMillis: notification.offerExpiresAtMillis)
                            .font(tokens.typography.body)
                            .foregroundStyle(tokens.colors.textPrimary)
                        Text(CoverageCopy.date(notification.sentAtMillis))
                            .font(tokens.typography.bodySecondary)
                            .foregroundStyle(tokens.colors.textSecondary)
                    }
                    overviewCard(content)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .disabled(model.coverage.isBusy || model.coverage.hasPendingCommand)
                .accessibilityIdentifier("coverage.notification.\(notification.eventId)")
                .listRowInsets(overviewCardInsets)
                .listRowSeparator(.hidden)
                .listRowBackground(Color.clear)
            }
        } header: {
            Text(CoverageCopy.text("notifications"))
                .font(tokens.typography.titleSection)
                .foregroundStyle(tokens.colors.textPrimary)
                .textCase(nil)
        }
    }

    @ViewBuilder
    private func notificationTitle(expiresAtMillis: Int64?) -> some View {
        if let expiresAtMillis {
            TimelineView(.periodic(from: .now, by: 1)) { _ in
                let title = CoverageCopy.notificationTitle(
                    expiresAtMillis: expiresAtMillis,
                    nowMillis: model.coverage.nowMillis
                )
                Text(title)
            }
        } else {
            Text(CoverageCopy.notificationTitle(expiresAtMillis: nil, nowMillis: 0))
        }
    }

    private func emptyOverviewRow(_ key: String) -> some View {
        let content = Text(CoverageCopy.text(key))
            .font(tokens.typography.body)
            .foregroundStyle(tokens.colors.textPrimary)
        return overviewCard(content)
            .listRowInsets(overviewCardInsets)
            .listRowBackground(Color.clear)
    }

    private func overviewCard(_ content: some View) -> some View {
        content
            .fixedSize(horizontal: false, vertical: true)
            .padding(tokens.spacing.lg)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                tokens.colors.surfaceSecondary,
                in: RoundedRectangle(cornerRadius: tokens.radius.md, style: .circular)
            )
    }

    private var overviewCardInsets: EdgeInsets {
        EdgeInsets(
            top: tokens.spacing.xs,
            leading: tokens.spacing.xs,
            bottom: tokens.spacing.xs,
            trailing: tokens.spacing.xs
        )
    }
}

@MainActor
func coverageScreenHeading(tokens: ReguertaDesignTokens, titleKey: String = "coverage.title") -> some View {
    let configuration = ReguertaScreenHeaderConfiguration(title: .localized(titleKey), allowsUnlimitedTitleLines: true)
    return ReguertaScreenHeaderView(configuration: configuration)
        .padding(.horizontal, tokens.layout.compactHorizontalPadding)
        .background(tokens.colors.surfacePrimary)
}

private enum CoverageDetailDialog: Identifiable {
    case confirmation(CoverageCommandDraft)
    case readFailure(CoverageRouteViewModel.ReadFailureDialog)

    var id: UUID {
        switch self {
        case .confirmation(let draft): draft.id
        case .readFailure(let failure): failure.id
        }
    }

    @MainActor
    func dismiss(in model: CoverageRouteViewModel) {
        switch self {
        case .confirmation(let draft):
            guard model.confirmationDraft?.id == draft.id else { return }
            model.draft = nil
        case .readFailure(let failure):
            model.dismissReadFailure(id: failure.id)
        }
    }
}

extension View {
    @MainActor
    func coverageNoticeOpenFailureDialog(model: CoverageRouteViewModel, isActive: Bool) -> some View {
        let failure = model.visibleReadFailureDialog
        let readFailure = isActive && failure?.kind == .noticeOpen ? failure : nil
        return allowsHitTesting(readFailure == nil)
            .disabled(readFailure != nil)
            .accessibilityHidden(readFailure != nil)
            .overlay {
                if let readFailure {
                    coverageReadFailureDialog(model: model, failure: readFailure)
                }
            }
    }

    @MainActor
    func coverageDetailDialog(model: CoverageRouteViewModel, caseID: String) -> some View {
        let dialog: CoverageDetailDialog?
        if model.casePath.last != caseID {
            dialog = nil
        } else if let failure = model.visibleReadFailureDialog, failure.kind == .detailRefresh {
            dialog = .readFailure(failure)
        } else {
            dialog = model.confirmationDraft.map(CoverageDetailDialog.confirmation)
        }
        let presentation = Binding(
            get: { dialog },
            set: { updated in
                if updated == nil {
                    dialog?.dismiss(in: model)
                }
            }
        )
        return allowsHitTesting(dialog == nil)
            .disabled(dialog != nil)
            .accessibilityHidden(dialog != nil)
            .fullScreenCover(item: presentation) { dialog in
                coverageDetailDialogContent(model: model, dialog: dialog)
                    .presentationBackground(.clear)
                    .interactiveDismissDisabled()
            }
    }

    @MainActor
    @ViewBuilder
    private func coverageDetailDialogContent(model: CoverageRouteViewModel, dialog: CoverageDetailDialog) -> some View {
        switch dialog {
        case .confirmation(let draft):
            if let noteKey = draft.action.confirmationDialogNoteKey {
                TimelineView(.periodic(from: .now, by: 1)) { _ in
                    let action = draft.action
                    let titleKey = switch action {
                    case .expire: "status_offer_expired"
                    case .decline: "decline_dialog_title"
                    default: "action_\(action.rawValue)"
                    }
                    let usesBackLabel = [.accept, .decline, .expire, .commitDraw, .revealDraw].contains(action)
                    let dismiss = { dialog.dismiss(in: model) }
                    reguertaDialog(
                        type: .info,
                        title: CoverageCopy.text(titleKey),
                        message: CoverageCopy.text(noteKey),
                        primaryAction: ReguertaDialogAction(
                            title: CoverageCopy.text(action == .expire ? "action_expire" : "confirm"),
                            accessibilityIdentifier: "coverage.confirm",
                            isEnabled: model.canConfirmDraft
                        ) {
                            Task {
                                guard model.confirmationDraft?.id == draft.id else { return }
                                await model.confirmDraft()
                            }
                        },
                        secondaryAction: ReguertaDialogAction(
                            title: usesBackLabel
                                ? CoverageCopy.text("dismiss") : l10n(AccessL10nKey.commonActionCancel),
                            accessibilityIdentifier: "coverage.dismiss",
                            action: dismiss
                        ),
                        keepsSecondaryActionFirst: true,
                        keepsContentInsideSafeArea: true
                    )
                    .accessibilityAction(.escape, dismiss)
                }
            }
        case .readFailure(let failure):
            coverageReadFailureDialog(model: model, failure: failure)
        }
    }

    @MainActor
    private func coverageReadFailureDialog(
        model: CoverageRouteViewModel,
        failure: CoverageRouteViewModel.ReadFailureDialog
    ) -> some View {
        let titleKey = failure.kind == .detailRefresh
            ? "detail_refresh_failure_title" : "notification_open_failure_title"
        let dismissID = failure.kind == .detailRefresh
            ? "coverage.detail.failureDismiss" : "coverage.notification.failureDismiss"
        let dismiss = { model.dismissReadFailure(id: failure.id) }
        return reguertaDialog(
            type: .error,
            title: CoverageCopy.text(titleKey),
            message: CoverageCopy.text("read_failure_message"),
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.commonActionClose),
                accessibilityIdentifier: dismissID,
                action: dismiss
            ),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, dismiss)
    }

    @MainActor
    @ViewBuilder
    func reguertaCoverageScrollSurface(tokens: ReguertaDesignTokens, isEnabled: Bool = true) -> some View {
        if isEnabled {
            scrollContentBackground(.hidden)
                .background(tokens.colors.surfacePrimary.ignoresSafeArea())
                .toolbarBackground(tokens.colors.surfacePrimary, for: .navigationBar)
                .toolbarBackgroundVisibility(.visible, for: .navigationBar)
        } else {
            self
        }
    }
}

@MainActor
func coverageRefreshButton(model: CoverageRouteViewModel) -> some View {
    Button {
        Task { await model.refresh() }
    } label: {
        Label("coverage.refresh", systemImage: "arrow.clockwise")
            .labelStyle(.iconOnly)
    }
    .accessibilityLabel(Text("coverage.refresh"))
    .accessibilityIdentifier("coverage.refresh")
    .disabled(!model.canRefresh)
}

#if DEBUG
#Preview("Coberturas admitidas", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    ShiftCoverageRouteView(model: model)
}

#Preview("Acceso cerrado", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.closedRoute()
    ShiftCoverageRouteView(model: model)
}
#endif
