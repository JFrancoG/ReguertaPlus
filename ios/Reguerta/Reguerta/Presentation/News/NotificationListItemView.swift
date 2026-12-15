import SwiftUI

struct NotificationListItemView: View {
    let tokens: ReguertaDesignTokens
    let item: NotificationListItem
    let dateText: String
    let shiftDetail: ShiftNotificationDetail?
    let isLoadingShiftDetail: Bool
    let session: AuthorizedSession?
    let onToggleShiftDetail: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            notificationMetadata
            if item.notification.isShiftDetailReference {
                shiftDetailDisclosure
                shiftDetailContent
            }
        }
        .padding(tokens.spacing.lg)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(item.isRead ? tokens.colors.surfacePrimary : tokens.colors.surfaceSecondary)
        .overlay(
            RoundedRectangle(cornerRadius: tokens.radius.md)
                .stroke(tokens.colors.borderSubtle.opacity(0.55), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: tokens.radius.md))
    }

    private var notificationMetadata: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(dateText)
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)

            HStack(alignment: .firstTextBaseline, spacing: tokens.spacing.sm) {
                Image(systemName: item.notification.iconSystemName)
                    .foregroundStyle(tokens.colors.textPrimary)
                    .accessibilityHidden(true)
                Text(item.notification.title)
                    .font(tokens.typography.titleCard)
                    .foregroundStyle(tokens.colors.textPrimary)
            }

            Text(item.notification.body)
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textPrimary)
        }
        .accessibilityElement(children: .combine)
        .accessibilityValue(Text(LocalizedStringKey(notificationStatusKey)))
    }

    private var shiftDetailDisclosure: some View {
        let isExpanded = isLoadingShiftDetail || shiftDetail != nil
        let statusKey = isExpanded ? AccessL10nKey.notificationsShiftDetailExpanded
            : AccessL10nKey.notificationsShiftDetailCollapsed
        return Button(action: onToggleShiftDetail) {
            HStack(spacing: tokens.spacing.sm) {
                Text(LocalizedStringKey(AccessL10nKey.notificationsShiftDetailAction))
                    .font(tokens.typography.label.weight(.semibold))
                    .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: tokens.spacing.sm)
                Image(systemName: isExpanded ? "chevron.up" : "chevron.down")
                    .font(.system(size: tokens.icons.standard, weight: .semibold))
                    .accessibilityHidden(true)
            }
            .frame(maxWidth: .infinity, minHeight: tokens.layout.minimumTouchTarget, alignment: .leading)
            .contentShape(Rectangle())
            .foregroundStyle(tokens.colors.actionPrimary)
        }
        .buttonStyle(.plain)
        .accessibilityValue(Text(LocalizedStringKey(statusKey)))
    }

    @ViewBuilder private var shiftDetailContent: some View {
        if isLoadingShiftDetail {
            HStack(spacing: tokens.spacing.xs) {
                ProgressView()
                Text(LocalizedStringKey(AccessL10nKey.notificationsShiftDetailLoading))
            }
            .font(tokens.typography.bodySecondary)
            .foregroundStyle(tokens.colors.textSecondary)
        } else if let shiftDetail {
            let shift = shiftDetail.shift
            let names = shift.assignedUserIds.map(resolvedDisplayName).joined(separator: ", ")
            Text(
                l10n(
                    AccessL10nKey.notificationsShiftDetailSummaryFormat,
                    l10n(shift.type.titleKey),
                    localizedShiftNotificationDateTime(shift.dateMillis)
                )
            )
            .font(tokens.typography.bodySecondary.weight(.semibold))
            .foregroundStyle(tokens.colors.textPrimary)
            Text(l10n(AccessL10nKey.notificationsShiftDetailAssignedMembersFormat, names))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textPrimary)
            if let helperUserID = shift.helperUserId {
                Text(l10n(AccessL10nKey.notificationsShiftDetailHelperFormat, resolvedDisplayName(helperUserID)))
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textPrimary)
            }
        }
    }

    private func resolvedDisplayName(_ memberID: String) -> String {
        guard let session else { return memberID }
        return displayName(for: memberID, in: session)
    }

    private var notificationStatusKey: String {
        item.isRead
            ? AccessL10nKey.notificationsStatusRead
            : AccessL10nKey.notificationsStatusUnread
    }
}

private extension NotificationEvent {
    var isShiftDetailReference: Bool {
        type == "shift_updated" && contentPolicy == .authorizedFetchRequired
    }
}
