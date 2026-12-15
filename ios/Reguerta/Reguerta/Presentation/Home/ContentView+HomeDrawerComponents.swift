import SwiftUI

private struct HomeDrawerScrollGeometry: Equatable {
    var viewportHeight: CGFloat = 0
    var offset: CGFloat = 0
}

struct HomeDrawerContentView: View {
    @State private var profileHeights = HomeDrawerProfileHeights()
    @State private var navigationHeight: CGFloat = 0
    @State private var navigationGeometry = HomeDrawerScrollGeometry()
    @State private var navigationPosition = ScrollPosition(edge: .top)

    let tokens: ReguertaDesignTokens
    let currentMember: Member?
    let sharedProfile: SharedProfile?
    let currentDestination: HomeDestination
    let installedVersion: String
    let isDevelopBuild: Bool
    var isOpen = true
    let onNavigate: (HomeDestination) -> Void
    let onCloseDrawer: () -> Void
    let onSignOut: () -> Void

    private var canManageProductCatalog: Bool {
        guard let currentMember else { return false }
        return currentMember.canManageProductCatalog
    }

    private var isProducer: Bool {
        currentMember?.canAccessReceivedOrders == true
    }

    private func localizedKey(_ key: String) -> LocalizedStringKey { LocalizedStringKey(key) }

    private var homeDrawerVersionText: String {
        let version = l10n(AccessL10nKey.homeShellVersion, installedVersion).lowercased()
        return isDevelopBuild ? "\(version) dev" : version
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            homeDrawerHeader
                .padding(.bottom, tokens.spacing.xs)

            homeDrawerNavigation

            Divider()
                .overlay(tokens.colors.borderSubtle.opacity(0.55))

            homeDrawerFooter
                .padding(.top, tokens.spacing.sm)
        }
    }

    private var homeDrawerNavigation: some View {
        VStack(spacing: 0) {
            Color.clear.frame(height: profileHeights.reserved).accessibilityHidden(true)
            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 0) {
                    Color.clear.frame(height: profileHeights.expansion).accessibilityHidden(true)
                    // Slight overflow must leave enough travel to consume the whole profile spacer.
                    homeDrawerNavigationOptions
                        .frame(minHeight: navigationOverflows ? navigationGeometry.viewportHeight : 0, alignment: .top)
                }
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollPosition($navigationPosition)
            .onScrollGeometryChange(for: HomeDrawerScrollGeometry.self) { geometry in
                HomeDrawerScrollGeometry(
                    viewportHeight: geometry.containerSize.height,
                    offset: max(0, geometry.contentOffset.y + geometry.contentInsets.top)
                )
            } action: { _, geometry in
                navigationGeometry = geometry
            }
            .accessibilityIdentifier("home.drawer.navigationScroll")
        }
        .overlay(alignment: .top) {
            HomeDrawerProfileView(
                tokens: tokens,
                member: currentMember,
                sharedProfile: sharedProfile,
                collapseProgress: profileCollapseProgress,
                heights: $profileHeights
            )
            .background(tokens.colors.surfacePrimary)
            .overlay(alignment: .bottom) {
                Divider().overlay(tokens.colors.borderSubtle.opacity(0.55))
            }
            .allowsHitTesting(false)
        }
        .onChange(of: isOpen) {
            guard navigationGeometry.offset > 0 else { return }
            var transaction = Transaction()
            transaction.disablesAnimations = true
            withTransaction(transaction) {
                navigationPosition.scrollTo(edge: .top)
                navigationGeometry.offset = 0
            }
        }
    }

    private var homeDrawerNavigationOptions: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            homeDrawerNavigationSections
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, tokens.spacing.sm)
        .fixedSize(horizontal: false, vertical: true)
        .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { navigationHeight = $0 }
    }

    private var navigationOverflows: Bool {
        navigationGeometry.viewportHeight > 0 &&
            navigationHeight + profileHeights.expansion > navigationGeometry.viewportHeight + 0.5
    }

    private var profileCollapseProgress: CGFloat {
        guard isOpen, navigationOverflows, profileHeights.expansion > 0 else { return 0 }
        return min(1, navigationGeometry.offset / profileHeights.expansion)
    }

    private var homeDrawerHeader: some View {
        HStack {
            ReguertaGlassIconButton(
                iconAction: ReguertaHeaderAction(
                    systemImageName: "chevron.left",
                    accessibilityLabel: .localized(AccessL10nKey.commonClose),
                    accessibilityIdentifier: "home.drawer.closeButton",
                    action: onCloseDrawer
                )
            )
            Spacer()
        }
    }

    @ViewBuilder
    private var homeDrawerNavigationSections: some View {
        homeDrawerItem("doc.text.fill", titleKey: AccessL10nKey.myOrders, destination: .myOrders)
        homeDrawerItem("calendar", titleKey: AccessL10nKey.shifts, destination: .shifts)
        homeDrawerItem("doc.text.magnifyingglass", titleKey: AccessL10nKey.homeShellActionBylaws, destination: .bylaws)
        homeDrawerItem("newspaper.fill", titleKey: AccessL10nKey.homeShellActionNews, destination: .news)
        homeDrawerItem("person.3.fill", titleKey: AccessL10nKey.homeShellActionProfile, destination: .profile)
        homeDrawerItem("gearshape.fill", titleKey: AccessL10nKey.homeShellActionSettings, destination: .settings)

        if canManageProductCatalog || isProducer {
            drawerDivider
        }
        if canManageProductCatalog {
            homeDrawerItem("shippingbox.fill", titleKey: AccessL10nKey.homeShellActionProducts, destination: .products)
        }
        if isProducer {
            homeDrawerItem(
                "tray.full.fill",
                titleKey: AccessL10nKey.homeShellActionReceivedOrdersHistory,
                destination: .receivedOrdersHistory
            )
        }

        if currentMember?.canManageMembers == true ||
            currentMember?.canSendAdminNotifications == true {
            drawerDivider
            if currentMember?.canManageMembers == true {
                homeDrawerItem("person.3.fill", titleKey: AccessL10nKey.homeShellActionUsers, destination: .users)
            }
            if currentMember?.canSendAdminNotifications == true {
                homeDrawerItem(
                    "megaphone.fill",
                    titleKey: AccessL10nKey.homeShellActionAdminBroadcast,
                    destination: .adminBroadcast
                )
            }
        }
    }

    private var homeDrawerFooter: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Button(action: onSignOut) {
                HStack(spacing: tokens.spacing.md) {
                    Image(systemName: "rectangle.portrait.and.arrow.right")
                        .font(.system(size: tokens.icons.standard, weight: .semibold))
                        .foregroundStyle(tokens.colors.actionPrimary)
                        .frame(width: tokens.icons.prominent)
                    Text(localizedKey(AccessL10nKey.signOut))
                        .font(tokens.typography.bodySecondary)
                        .foregroundStyle(tokens.colors.textPrimary)
                    Spacer(minLength: tokens.spacing.sm)
                }
                .frame(minHeight: tokens.layout.minimumTouchTarget)
                .padding(.horizontal, tokens.spacing.sm)
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("home.drawer.signOutButton")

            Text(homeDrawerVersionText)
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
            .frame(maxWidth: .infinity, alignment: .center)
        }
    }

    private var drawerDivider: some View {
        Divider()
            .overlay(tokens.colors.borderSubtle.opacity(0.55))
            .padding(.vertical, tokens.spacing.xs)
    }

    private func homeDrawerItem(_ systemImage: String, titleKey: String, destination: HomeDestination) -> some View {
        Button {
            onNavigate(destination)
        } label: {
            HStack(spacing: tokens.spacing.md) {
                Image(systemName: systemImage)
                    .font(.system(size: tokens.icons.standard, weight: .semibold))
                    .foregroundStyle(tokens.colors.actionPrimary)
                    .frame(width: tokens.icons.prominent)
                Text(localizedKey(titleKey))
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textPrimary)
                Spacer(minLength: tokens.spacing.sm)
            }
            .frame(minHeight: tokens.layout.minimumTouchTarget)
            .padding(.horizontal, tokens.spacing.sm)
            .background(
                currentDestination == destination
                ? tokens.colors.actionPrimary.opacity(0.10)
                : Color.clear
            )
            .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("home.drawer.item.\(destination.rawValue)")
    }
}
