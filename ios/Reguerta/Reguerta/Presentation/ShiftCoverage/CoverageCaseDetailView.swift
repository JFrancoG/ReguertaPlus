import SwiftUI

struct CoverageCaseDetailView: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let model: CoverageRouteViewModel
    let caseId: String

    var body: some View {
        let failure = model.visibleDetailRefreshFailure
        let presentation = Binding(
            get: { failure },
            set: { updated in
                if updated == nil, let failure {
                    model.dismissDetailRefreshFailure(id: failure.id)
                }
            }
        )
        TimelineView(.periodic(from: .now, by: 1)) { _ in
            List {
                if dynamicTypeSize.isAccessibilitySize {
                    Text(CoverageCopy.text("title"))
                        .font(.title.bold())
                        .fixedSize(horizontal: false, vertical: true)
                        .accessibilityAddTraits(.isHeader)
                }
                CoverageFeedbackSection(model: model.coverage)
                if model.hasCurrentSession, let item = model.coverage.caseItem(caseId) {
                    let actionsBlocked = model.coverage.isDetailActionBlocked(for: caseId)
                    let actions = model.coverage.actions(for: item, showDisabled: actionsBlocked)
                    Section {
                        Text(CoverageCopy.text(item.type.rawValue)).font(.headline)
                        Text(CoverageCopy.shiftDate(item.scheduledAtMillis))
                        Text(CoverageCopy.text("status_\(item.status.rawValue)"))
                            .accessibilityIdentifier("coverage.status")
                        LabeledContent(CoverageCopy.text("absent"), value: model.coverage.memberName(item.absentUserId))
                        if let accepted = item.acceptedUserId {
                            LabeledContent(CoverageCopy.text("replacement"), value: model.coverage.memberName(accepted))
                        }
                        if let phase = item.selectionPhase {
                            Text(CoverageCopy.text("phase_\(phase.rawValue)"))
                        }
                        if !item.writable {
                            Text(CoverageCopy.text("read_only"))
                        }
                        if item.status == .offered, let offer = item.offer {
                            LabeledContent(
                                CoverageCopy.text("offer_recipient"),
                                value: model.coverage.memberName(offer.userId)
                            )
                            LabeledContent(
                                CoverageCopy.text("offer_deadline"),
                                value: CoverageCopy.date(offer.expiresAtMillis)
                            )
                        }
                        if item.status == .open, let closes = item.phaseClosesAtMillis {
                            LabeledContent {
                                Text(CoverageCopy.date(closes))
                            } label: {
                                Text(CoverageCopy.phaseDeadline(item.selectionPhase))
                            }
                        } else if let closes = item.volunteerClosesAtMillis {
                            LabeledContent(CoverageCopy.text("volunteer_deadline"), value: CoverageCopy.date(closes))
                        }
                        if let administration = item.administration {
                            LabeledContent(CoverageCopy.text("reason"), value: administration.reason)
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
                    Section {
                        ForEach(actions, id: \.rawValue) { action in
                            Button(CoverageCopy.text("action_\(action.rawValue)")) { model.present(action, item: item) }
                                .accessibilityIdentifier("coverage.action.\(action.rawValue)")
                                .disabled(actionsBlocked)
                        }
                    }
                }
            }
        }
        .navigationTitle(dynamicTypeSize.isAccessibilitySize ? "" : CoverageCopy.text("title"))
        .navigationBarTitleDisplayMode(dynamicTypeSize.isAccessibilitySize ? .inline : .automatic)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    Task { await model.refreshDetail(caseId) }
                } label: {
                    Label("coverage.refresh", systemImage: "arrow.clockwise")
                        .labelStyle(.iconOnly)
                }
                .accessibilityIdentifier("coverage.refresh")
                .disabled(!model.canRefreshDetail)
            }
        }
        .allowsHitTesting(failure == nil)
        .disabled(failure != nil)
        .accessibilityHidden(failure != nil)
        .fullScreenCover(item: presentation) { failure in
            detailRefreshFailureDialog(failure)
                .presentationBackground(.clear)
                .interactiveDismissDisabled()
        }
    }

    private func detailRefreshFailureDialog(_ failure: CoverageRouteViewModel.DetailRefreshFailure) -> some View {
        let dismiss = { model.dismissDetailRefreshFailure(id: failure.id) }
        return reguertaDialog(
            type: .error,
            title: CoverageCopy.text("detail_refresh_failure_title"),
            message: CoverageCopy.text("read_failure_message"),
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.commonActionClose),
                accessibilityIdentifier: "coverage.detail.failureDismiss",
                action: dismiss
            ),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, dismiss)
    }
}

#if DEBUG
#Preview("Ensayo local", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    NavigationStack { CoverageCaseDetailView(model: model, caseId: "preview-case") }
        .task {
            model.casePath = ["preview-case"]
            await model.coverage.refresh()
        }
}
#endif
