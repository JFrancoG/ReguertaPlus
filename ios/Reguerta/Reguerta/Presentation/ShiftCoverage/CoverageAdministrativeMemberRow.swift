import SwiftUI

struct CoverageAdministrativeMemberRow: View {
    private static let standardActionWidth: CGFloat = 196

    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @ScaledMetric(relativeTo: .body) private var contentSpacing: CGFloat = 12
    let member: ShiftCoverageAdministrationSnapshot.Member
    let writable: Bool
    let model: CoverageRouteViewModel
    let focus: AccessibilityFocusState<CoverageAdministrationView.ActionFocus?>.Binding
    let present: (CoverageAdministrationDraft.Subject) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: contentSpacing) {
            Text(member.displayName).font(tokens.typography.titleCard)
            Text(CoverageCopy.membershipStatus(member))
                .foregroundStyle(tokens.colors.textSecondary)
            if member.pendingQueueTransition {
                Text(CoverageCopy.text("admin_queue_pending"))
            }
            ForEach(member.reserves, id: \.type) { reserve in
                VStack(alignment: .leading) {
                    Text(CoverageCopy.text(reserve.type.rawValue)).fontWeight(.semibold)
                    Text(CoverageCopy.text(reserve.active ? "reserve_active" : "reserve_inactive"))
                    if reserve.active {
                        Text("coverage.admin_reserve_entered \(CoverageCopy.date(reserve.enteredAtMillis))")
                            .foregroundStyle(tokens.colors.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .accessibilityElement(children: .combine)
            }
            ForEach(member.credits, id: \.type) { credits in
                VStack(alignment: .leading) {
                    Text(CoverageCopy.text(credits.type.rawValue)).fontWeight(.semibold)
                    LabeledContent(CoverageCopy.text("admin_pending_credits"), value: credits.pendingCount.formatted())
                    LabeledContent(CoverageCopy.text("admin_used_credits"), value: credits.consumedCount.formatted())
                    LabeledContent(
                        CoverageCopy.text("admin_cancelled_credits"), value: credits.cancelledCount.formatted()
                    )
                }
            }
            VStack(spacing: contentSpacing) {
                memberActionButton(
                    "coverage.admin_apply_status",
                    identifier: "coverage.admin.reconcile.\(member.userId)"
                ) {
                    present(.reconcile(member))
                }
                .accessibilityFocused(focus, equals: .reconcile(member.userId))
                if member.allowsPermanentDeparture {
                    memberActionButton(
                        "coverage.admin_departure_button",
                        variant: .destructive,
                        identifier: "coverage.admin.departure.\(member.userId)"
                    ) {
                        present(.permanentDeparture(member))
                    }
                    .accessibilityFocused(focus, equals: .departure(member.userId))
                }
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: dynamicTypeSize.isAccessibilitySize ? .infinity : Self.standardActionWidth)
            .frame(maxWidth: .infinity)
        }
        .font(tokens.typography.bodySecondary)
        .foregroundStyle(tokens.colors.textPrimary)
    }

    private func memberActionButton(
        _ title: LocalizedStringKey,
        variant: ReguertaButtonVariant = .primary,
        identifier: String,
        action: @escaping () -> Void
    ) -> some View {
        let isEnabled = writable && model.canAdminister
        return reguertaButton(
            title,
            variant: variant,
            isEnabled: isEnabled,
            horizontalContentPadding: tokens.spacing.sm,
            disabledBackgroundColor: tokens.colors.disabledActionBackground,
            accessibilityIdentifier: identifier,
            action: action
        )
        .overlay {
            if !isEnabled {
                Capsule()
                    .strokeBorder(tokens.colors.borderSubtle, lineWidth: 1)
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
            }
        }
    }
}

#if DEBUG
#Preview("Socio inactivo", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model().route
    @Previewable @AccessibilityFocusState var focusedAction: CoverageAdministrationView.ActionFocus?
    List {
        CoverageAdministrativeMemberRow(
            member: CoveragePreviewAccess.administration.members[0],
            writable: true,
            model: model,
            focus: $focusedAction
        ) { model.presentAdministration($0) }
    }
}
#endif
