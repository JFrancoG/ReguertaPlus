import SwiftUI

private struct ShiftSwapFeedbackDialogCopy {
    var type: ReguertaDialogType = .info
    let titleKey: String
    var messageKey: String?
    let dismissIdentifier: String

    static func unavailableShift(_ feedback: ShiftSwapRouteFeedback) -> Self {
        let isResponse = feedback == .responseShiftUnavailable
        return Self(
            titleKey: AccessL10nKey.shiftSwapResponseShiftUnavailableTitle,
            messageKey: isResponse ? AccessL10nKey.shiftSwapResponseShiftUnavailableMessage
                : AccessL10nKey.shiftSwapApplyAssignmentsChangedMessage,
            dismissIdentifier: isResponse ? "shifts.swapResponse.shiftUnavailableDismiss"
                : "shifts.swapApply.assignmentsChangedDismiss"
        )
    }

    static func unavailableCandidate(_ feedback: ShiftSwapRouteFeedback) -> Self {
        Self(
            titleKey: AccessL10nKey.shiftSwapCandidateUnavailableTitle,
            messageKey: AccessL10nKey.shiftSwapCandidateUnavailableMessage,
            dismissIdentifier: feedback == .applyParticipantInactive ? "shifts.swapApply.participantUnavailableDismiss"
                : "shifts.swapApply.candidateUnavailableDismiss"
        )
    }

    static func swapRecovery(_ feedback: ShiftSwapRouteFeedback) -> Self {
        if case .applyRequestedShiftPassed = feedback {
            return Self(
                titleKey: AccessL10nKey.shiftSwapRequestedShiftPassedTitle,
                messageKey: AccessL10nKey.shiftSwapRequestedShiftPassedMessage,
                dismissIdentifier: "shifts.swapApply.requestedShiftPassedDismiss"
            )
        }
        if case .applyCandidateExpired(let isDelivery) = feedback {
            return Self(
                titleKey: AccessL10nKey.shiftSwapApplyDeadlinePassedTitle,
                messageKey: isDelivery ? AccessL10nKey.shiftSwapDeliveryDeadlinePassedMessage
                    : AccessL10nKey.shiftSwapOfferedShiftExpiredMessage,
                dismissIdentifier: "shifts.swapApply.deadlinePassedDismiss"
            )
        }
        if case .requestClosed(_, let action, let isCancelled) = feedback {
            let closedMessage = action == .cancel ? AccessL10nKey.shiftSwapCancelClosedMessage
                : AccessL10nKey.shiftSwapApplyClosedMessage
            return Self(
                titleKey: isCancelled ? AccessL10nKey.shiftSwapCancellationConfirmedTitle
                    : AccessL10nKey.shiftSwapResponseClosedTitle,
                messageKey: isCancelled ? AccessL10nKey.shiftSwapApplyAlreadyCancelledMessage : closedMessage,
                dismissIdentifier: action == .cancel ? "shifts.swapCancellation.closedDismiss"
                    : "shifts.swapApply.closedDismiss"
            )
        }
        return Self(
            titleKey: AccessL10nKey.shiftSwapApplyUnconfirmedTitle,
            messageKey: AccessL10nKey.shiftSwapApplyUnconfirmedMessage,
            dismissIdentifier: "shifts.swapApply.unconfirmedDismiss"
        )
    }

    static func recordedResponse(_ response: ShiftSwapResponseStatus) -> Self {
        Self(
            titleKey: AccessL10nKey.shiftSwapRequestResponseRecordedTitle,
            messageKey: response == .available
                ? AccessL10nKey.shiftSwapRequestResponseRecordedMessage
                : AccessL10nKey.shiftSwapDeclineRecordedMessage,
            dismissIdentifier: "shifts.swapResponse.recordedDismiss"
        )
    }
}

extension HomeShellView {
    @ViewBuilder
    var shiftsRoute: some View {
        ShiftsRouteView(
            tokens: tokens,
            viewModel: rootViewModel.shiftsViewModel,
            onOpenCoverage: { rootViewModel.homeDestination = .shiftCoverage },
            onStartSwapRequestForShift: rootViewModel.openShiftSwapForm(for:),
            onRespondToSwap: { requestId, candidateShiftId, response in
                _ = rootViewModel.startRespondingToShiftSwap(
                    requestId: requestId, candidateShiftId: candidateShiftId, response: response
                )
            },
            onConfirmSwap: { requestId, candidate in
                _ = rootViewModel.startApplyingShiftSwap(requestId: requestId, candidate: candidate)
            },
            onCancelSwap: { requestId in
                _ = rootViewModel.startCancellingShiftSwap(requestId: requestId)
            }
        )
    }

    var shiftSwapRequestRoute: some View {
        let shiftsViewModel = rootViewModel.shiftsViewModel
        let shift = shiftsViewModel.shiftsFeed.first(where: { $0.id == shiftsViewModel.shiftSwapDraft.shiftId })

        return ShiftSwapRequestRouteView(
            tokens: tokens,
            viewModel: shiftsViewModel,
            shift: shift,
            shiftDisplayLabel: shiftSwapDraftDisplayLabel(shift),
            onSave: {
                _ = rootViewModel.startShiftSwapRequestSave()
            }
        )
    }

    var shiftSwapSubmissionStatusRoute: some View {
        let shiftsViewModel = rootViewModel.shiftsViewModel
        let draft = shiftsViewModel.shiftSwapDraft
        let shift = shiftsViewModel.shiftsFeed.first { $0.id == draft.shiftId }
        let copy = ShiftSwapCopy.localized
        let hasReason = !draft.reason.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        return ShiftSwapSubmissionStatusRouteView(
            shiftLabel: copy.shift(shiftSwapDraftDisplayLabel(shift)),
            reason: hasReason ? copy.reason(draft.reason) : nil,
            status: shiftsViewModel.shiftSwapSubmissionStatus(for: draft.shiftId),
            canCheck: shiftsViewModel.activeShiftSwapSubmissionCheck == nil
        ) {
            _ = shiftsViewModel.requestShiftSwapSubmissionCheck(for: draft.shiftId)
        }
    }

    private func shiftSwapDraftDisplayLabel(_ shift: ShiftAssignment?) -> String {
        let shiftsViewModel = rootViewModel.shiftsViewModel
        guard let shift else { return shiftsViewModel.shiftSwapDraft.shiftId }
        return shiftsViewModel.shiftSwapDisplayLabel(shift, memberId: shift.assignedUserIds.first ?? shift.helperUserId)
    }

    func shiftSwapFeedbackDialog(_ presentation: ShiftSwapRouteFeedbackPresentation) -> some View {
        let copy = shiftSwapFeedbackCopy(presentation.feedback)
        let dismiss = { rootViewModel.dismissShiftSwapFeedback(id: presentation.id) }
        let closeTitle = presentation.feedback.usesCloseAction
            ? AccessL10nKey.commonClose : AccessL10nKey.shiftSwapRequestActionAcknowledge
        let close = ReguertaDialogAction(
            title: l10n(closeTitle),
            accessibilityIdentifier: copy.dismissIdentifier,
            action: dismiss
        )
        let read = shiftSwapReadAction(presentation)
        return reguertaDialog(
            type: copy.type,
            title: l10n(copy.titleKey),
            message: copy.messageKey.map { l10n($0) } ?? "",
            primaryAction: read ?? close,
            secondaryAction: read == nil ? nil : close,
            keepsSecondaryActionFirst: read != nil,
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, dismiss)
    }

    private func shiftSwapFeedbackCopy(_ feedback: ShiftSwapRouteFeedback) -> ShiftSwapFeedbackDialogCopy {
        switch feedback {
        case .createRejection(let rejection):
            ShiftSwapFeedbackDialogCopy(
                type: .error,
                titleKey: AccessL10nKey.shiftSwapRequestRejectionTitle,
                messageKey: rejection == .noCandidates
                    ? AccessL10nKey.shiftSwapRequestRejectionNoCandidates
                    : AccessL10nKey.shiftSwapRequestRejectionInvalidDetails,
                dismissIdentifier: "shifts.swapSubmission.rejectionDismiss"
            )
        case .cancellationRejection:
            ShiftSwapFeedbackDialogCopy(
                type: .error,
                titleKey: AccessL10nKey.shiftSwapRequestCancellationRejectionTitle,
                dismissIdentifier: "shifts.swapCancellation.rejectionDismiss"
            )
        case .cancellationUnconfirmed:
            ShiftSwapFeedbackDialogCopy(
                titleKey: AccessL10nKey.shiftSwapCancellationUnconfirmedTitle,
                messageKey: AccessL10nKey.shiftSwapCancellationUnconfirmedMessage,
                dismissIdentifier: "shifts.swapCancellation.unconfirmedDismiss"
            )
        case .cancellationConfirmed:
            ShiftSwapFeedbackDialogCopy(
                titleKey: AccessL10nKey.shiftSwapCancellationConfirmedTitle,
                dismissIdentifier: "shifts.swapCancellation.confirmedDismiss"
            )
        case .responseClosed:
            ShiftSwapFeedbackDialogCopy(
                titleKey: AccessL10nKey.shiftSwapResponseClosedTitle,
                messageKey: AccessL10nKey.shiftSwapResponseClosedMessage,
                dismissIdentifier: "shifts.swapResponse.closedDismiss"
            )
        case .responseUnconfirmed:
            ShiftSwapFeedbackDialogCopy(
                titleKey: AccessL10nKey.shiftSwapResponseUnconfirmedTitle,
                messageKey: AccessL10nKey.shiftSwapResponseUnconfirmedMessage,
                dismissIdentifier: "shifts.swapResponse.unconfirmedDismiss"
            )
        case .responseRecorded(let response): .recordedResponse(response)
        case .responseShiftUnavailable, .applyAssignmentsChanged: .unavailableShift(feedback)
        case .candidateUnavailable, .applyParticipantInactive: .unavailableCandidate(feedback)
        case .applyRequestedShiftPassed, .applyCandidateExpired, .requestClosed, .applyUnconfirmed:
            .swapRecovery(feedback)
        }
    }

    private func shiftSwapReadAction(_ presentation: ShiftSwapRouteFeedbackPresentation) -> ReguertaDialogAction? {
        let titleKey: String
        let identifier: String
        let isEnabled: Bool
        switch presentation.feedback {
        case .cancellationUnconfirmed:
            titleKey = AccessL10nKey.shiftSwapCancellationUnconfirmedCheck
            identifier = "shifts.swapCancellation.check"
            isEnabled = true
        case .responseClosed:
            titleKey = "coverage.refresh"
            identifier = "shifts.swapResponse.closedRefresh"
            isEnabled = true
        case .candidateUnavailable:
            titleKey = "coverage.refresh"
            identifier = "shifts.swapApply.candidateUnavailableRefresh"
            isEnabled = !rootViewModel.shiftsViewModel.isLoadingShifts
        case .responseUnconfirmed:
            titleKey = AccessL10nKey.shiftSwapCancellationUnconfirmedCheck
            identifier = "shifts.swapResponse.check"
            isEnabled = !rootViewModel.shiftsViewModel.isLoadingShifts
        case .applyUnconfirmed:
            titleKey = AccessL10nKey.shiftSwapCancellationUnconfirmedCheck
            identifier = "shifts.swapApply.check"
            isEnabled = !rootViewModel.shiftsViewModel.isLoadingShifts
        default:
            return nil
        }
        return ReguertaDialogAction(title: l10n(titleKey), accessibilityIdentifier: identifier, isEnabled: isEnabled) {
            rootViewModel.refreshAfterShiftSwapFeedback(id: presentation.id)
        }
    }

    func appliedShiftSwapFeedbackDialog(_ presentation: AppliedShiftSwapFeedbackPresentation) -> some View {
        let dismiss = { rootViewModel.dismissAppliedShiftSwapFeedback(presentation) }
        return reguertaDialog(
            type: .info,
            title: l10n(AccessL10nKey.shiftSwapRequestStatusApplied),
            message: presentation.message,
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.shiftSwapRequestActionAcknowledge),
                accessibilityIdentifier: "shifts.swapApplied.acknowledge",
                action: dismiss
            ),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, dismiss)
        .id(presentation.requestID)
    }

    var newsListRoute: some View {
        let newsNotificationsViewModel = rootViewModel.newsNotificationsViewModel
        return NewsListRouteView(
            tokens: tokens,
            viewModel: newsNotificationsViewModel,
            loadNewsImageData: loadNewsImageData,
            newsMetaText: { article in
                l10n(AccessL10nKey.newsMetaFormat, article.publishedBy)
            },
            onCreateNews: {
                rootViewModel.homeDestination = .publishNews
            },
            onEditNews: {
                rootViewModel.homeDestination = .publishNews
            }
        )
    }

    var newsEditorRoute: some View {
        NewsEditorRouteView(tokens: tokens, viewModel: rootViewModel.newsNotificationsViewModel)
    }

    var productsRoute: some View {
        ProductsRouteView(
            tokens: tokens,
            viewModel: rootViewModel.productsViewModel
        )
    }

    @ViewBuilder
    var usersRoute: some View {
        UsersRouteView(
            tokens: tokens,
            viewModel: rootViewModel.usersViewModel
        )
    }

    var myOrderRoute: some View {
        MyOrderRouteView(
            tokens: tokens,
            viewModel: rootViewModel.myOrderViewModel,
            context: MyOrderRouteContext(
                products: rootViewModel.productsViewModel.myOrderProducts,
                seasonalCommitments: rootViewModel.productsViewModel.myOrderSeasonalCommitments,
                shifts: rootViewModel.shiftsViewModel.shiftsFeed,
                defaultDeliveryDayOfWeek: rootViewModel.shiftsViewModel.defaultDeliveryDayOfWeek,
                deliveryCalendarOverrides: rootViewModel.shiftsViewModel.deliveryCalendarOverrides,
                nowMillis: rootViewModel.shiftsViewModel.currentNowMillis,
                isLoading: rootViewModel.productsViewModel.isLoadingOrderingProducts ||
                    !rootViewModel.productsViewModel.hasLoadedOrderingProducts,
                currentMember: currentHomeMember,
                members: currentHomeSession?.members ?? [],
                environment: currentHomeSession?.environment ?? .develop
            ),
            cartOpenRequests: rootViewModel.myOrderCartOpenRequests,
            onCartUnitsChange: { units in
                rootViewModel.myOrderCartUnits = units
            },
            onCheckoutSuccessAcknowledge: {
                rootViewModel.homeDestination = .dashboard
            }
        )
    }

    var myOrdersHistoryRoute: some View {
        MyOrdersHistoryRouteView(
            tokens: tokens,
            viewModel: rootViewModel.myOrdersHistoryViewModel,
            context: MyOrdersHistoryRouteContext(
                currentMember: currentHomeMember,
                nowMillis: rootViewModel.shiftsViewModel.currentNowMillis,
                environment: currentHomeSession?.environment ?? .develop
            )
        )
    }

    var receivedOrdersRoute: some View {
        ReceivedOrdersRouteView(
            tokens: tokens,
            viewModel: rootViewModel.receivedOrdersViewModel,
            context: ReceivedOrdersRouteContext(
                currentMember: currentHomeMember,
                shifts: rootViewModel.shiftsViewModel.shiftsFeed,
                defaultDeliveryDayOfWeek: rootViewModel.shiftsViewModel.defaultDeliveryDayOfWeek,
                deliveryCalendarOverrides: rootViewModel.shiftsViewModel.deliveryCalendarOverrides,
                nowMillis: rootViewModel.shiftsViewModel.currentNowMillis,
                environment: currentHomeSession?.environment ?? .develop
            )
        )
    }

    var receivedOrdersHistoryRoute: some View {
        ReceivedOrdersHistoryRouteView(
            tokens: tokens,
            viewModel: rootViewModel.receivedOrdersHistoryViewModel,
            context: ReceivedOrdersHistoryRouteContext(
                currentMember: currentHomeMember,
                nowMillis: rootViewModel.shiftsViewModel.currentNowMillis,
                environment: currentHomeSession?.environment ?? .develop
            )
        )
    }

    func notificationDetailFailureDialog(id: UInt64) -> some View {
        let dismiss = { rootViewModel.newsNotificationsViewModel.dismissNotificationDetailFailure(id: id) }
        return reguertaDialog(
            type: .error,
            title: l10n(AccessL10nKey.notificationsShiftDetailFailureTitle),
            message: l10n(AccessL10nKey.feedbackUnableLoadData),
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.shiftSwapRequestActionAcknowledge),
                accessibilityIdentifier: "notifications.shiftDetail.failureDismiss",
                action: dismiss
            ),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, dismiss)
    }

    var notificationsListRoute: some View {
        let newsNotificationsViewModel = rootViewModel.newsNotificationsViewModel
        return NotificationsListRouteView(
            tokens: tokens,
            viewModel: newsNotificationsViewModel,
            notificationDateText: { notification in
                localizedNotificationDate(notification.sentAtMillis)
            },
            onToggleShiftDetail: { eventID in
                Task {
                    guard rootViewModel.isHomeRoute, rootViewModel.homeDestination == .notifications else { return }
                    if ShiftNotificationPushReference(eventID: eventID).isCoverage {
                        _ = await rootViewModel.openShiftNotificationPush(eventID: eventID)
                    } else {
                        await newsNotificationsViewModel.toggleNotificationDetail(eventID: eventID)
                    }
                }
            }
        )
    }

    @ViewBuilder
    var sharedProfileRoute: some View {
        if let session = currentHomeSession {
            SharedProfileHubRoute(
                tokens: tokens,
                session: session,
                viewModel: rootViewModel.sharedProfileViewModel,
                displayName: { displayName(for: $0, session: session) }
            )
        }
    }

    var notificationEditorRoute: some View {
        NotificationEditorRouteView(tokens: tokens, viewModel: rootViewModel.newsNotificationsViewModel)
    }

    @ViewBuilder
    var settingsRoute: some View {
        SettingsRouteView(
            tokens: tokens,
            session: currentHomeSession,
            shiftsViewModel: rootViewModel.shiftsViewModel,
            productsViewModel: rootViewModel.productsViewModel,
            isDevelopImpersonationEnabled: sessionViewModel.isDevelopImpersonationEnabled,
            isImpersonationExpanded: rootBinding(\.isImpersonationExpanded),
            nowOverrideMillis: rootViewModel.nowOverrideMillis,
            onClearImpersonation: sessionViewModel.clearImpersonation,
            onImpersonate: { memberId in
                sessionViewModel.impersonate(memberId: memberId)
            },
            onSetNowOverrideMillis: rootViewModel.setNowOverrideMillis,
            onShiftNowByDays: rootViewModel.shiftNowByDays
        )
    }

    @ViewBuilder func placeholderRoute(subtitleKey: String) -> some View {
        reguertaCard {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                Text(localizedKey(subtitleKey))
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textSecondary)
            }
        }
    }

    @ViewBuilder
    func cardContainer<Content: View>(
        @ViewBuilder content: () -> Content
    ) -> some View {
        content()
            .padding(tokens.spacing.lg)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(tokens.colors.surfacePrimary)
            .overlay(
                RoundedRectangle(cornerRadius: tokens.radius.md)
                    .stroke(tokens.colors.borderSubtle, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: tokens.radius.md))
    }
}
