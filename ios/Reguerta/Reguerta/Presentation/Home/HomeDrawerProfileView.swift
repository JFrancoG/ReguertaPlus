import SwiftUI

struct HomeDrawerProfileHeights: Equatable {
    var expanded: CGFloat = 0
    var compact: CGFloat = 0

    var reserved: CGFloat { min(expanded, compact) }
    var expansion: CGFloat { expanded - reserved }
}

struct HomeDrawerProfileView: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.layoutDirection) private var layoutDirection
    @Environment(\.reguertaMotionPolicy) private var motionPolicy

    let tokens: ReguertaDesignTokens
    let member: Member?
    let sharedProfile: SharedProfile?
    let collapseProgress: CGFloat
    @Binding var heights: HomeDrawerProfileHeights

    private let expandedAvatarSize: CGFloat = 76
    private let compactAvatarSize: CGFloat = 40

    private var compactIdentityInset: CGFloat { compactAvatarSize + tokens.spacing.md }

    private var avatarProgress: CGFloat {
        if motionPolicy.reducesMotion { return collapseProgress == 0 ? 0 : 1 }
        let stackedHeightSavings = expandedAvatarSize - compactAvatarSize + tokens.spacing.sm
        // Clear room for the name and email before the shrinking frame could clip the stacked arrangement.
        return min(1, collapseProgress * max(2, heights.expansion / stackedHeightSavings))
    }

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            let compactContentHeight = max(0, heights.compact - tokens.spacing.sm)
            let compact = avatarProgress == 1
            let avatarSize = interpolate(expandedAvatarSize, compactAvatarSize, progress: avatarProgress)
            let avatarX = interpolate(width / 2, compactAvatarSize / 2, progress: avatarProgress)
            let avatarY = compact ? compactContentHeight / 2 : avatarSize / 2
            avatar(size: avatarSize)
                .position(x: mirrored(avatarX, within: width), y: avatarY)

            if let member {
                let identityInset = compact ? compactIdentityInset : 0
                let identityWidth = max(0, width - identityInset)
                let expandedIdentityTop = expandedAvatarSize + tokens.spacing.md
                let expandedIdentityHeight = heights.expanded - expandedIdentityTop - tokens.spacing.sm
                let stackedGap = interpolate(tokens.spacing.md, tokens.spacing.xs, progress: avatarProgress)
                let stackedIdentityY = avatarY + avatarSize / 2 + stackedGap + expandedIdentityHeight / 2
                identity(member, compact: compact)
                    .frame(width: identityWidth)
                    .position(
                        x: mirrored(identityInset + identityWidth / 2, within: width),
                        y: compact ? compactContentHeight / 2 : stackedIdentityY
                    )
            }
        }
        .frame(height: interpolate(heights.expanded, heights.reserved, progress: collapseProgress))
        .clipped()
        .overlay(alignment: .top) {
            // Both sizes are measured independently of scroll progress and available height.
            ZStack(alignment: .top) {
                measuringProfile(compact: false)
                    .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { heights.expanded = $0 }
                measuringProfile(compact: true)
                    .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { heights.compact = $0 }
            }
        }
    }

    private func measuringProfile(compact: Bool) -> some View {
        let layout = compact
            ? AnyLayout(HStackLayout(spacing: tokens.spacing.md))
            : AnyLayout(VStackLayout(spacing: tokens.spacing.md))
        let avatarSize = compact ? compactAvatarSize : expandedAvatarSize
        return layout {
            Color.clear.frame(width: avatarSize, height: avatarSize)
            if let member { identity(member, compact: compact) }
        }
        .frame(maxWidth: .infinity)
        .padding(.bottom, tokens.spacing.sm)
        .fixedSize(horizontal: false, vertical: true)
        .hidden()
        .accessibilityHidden(true)
    }

    private func identity(_ member: Member, compact: Bool) -> some View {
        let familyNames = sharedProfile?.familyNames ?? ""
        let name = familyNames.isEmpty ? member.displayName : familyNames
        let spacing = compact ? tokens.spacing.xs : tokens.spacing.md
        return VStack(alignment: compact ? .leading : .center, spacing: spacing) {
            Text(name)
                .font(compact ? tokens.typography.bodySecondary : tokens.typography.titleCard)
                .foregroundStyle(tokens.colors.textPrimary)
            Text(member.normalizedEmail)
                .font(compact ? tokens.typography.labelRegular : tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
        }
        .multilineTextAlignment(compact ? .leading : .center)
        .lineLimit(dynamicTypeSize.isAccessibilitySize ? 2 : 1)
        .frame(maxWidth: .infinity, alignment: compact ? .leading : .center)
        .fixedSize(horizontal: false, vertical: true)
    }

    private func avatar(size: CGFloat) -> some View {
        avatarImage
            .frame(width: size, height: size)
            .clipShape(Circle())
            .overlay(Circle().stroke(tokens.colors.actionPrimary.opacity(0.36), lineWidth: 1))
            .accessibilityLabel(LocalizedStringKey(AccessL10nKey.homeShellProfilePlaceholder))
    }

    @ViewBuilder private var avatarImage: some View {
        if let photo = sharedProfile?.photoUrl, !photo.isEmpty, let url = URL(string: photo) {
            AsyncImage(url: url) { image in
                image.resizable().scaledToFill()
            } placeholder: {
                logo
            }
        } else {
            logo.background(tokens.colors.actionPrimary.opacity(0.14))
        }
    }

    private var logo: some View {
        Image("brand_logo")
            .resizable()
            .scaledToFit()
            .padding(interpolate(tokens.spacing.sm, tokens.spacing.xs, progress: avatarProgress))
    }

    private func interpolate(_ expanded: CGFloat, _ compact: CGFloat, progress: CGFloat) -> CGFloat {
        expanded + (compact - expanded) * progress
    }

    private func mirrored(_ coordinate: CGFloat, within width: CGFloat) -> CGFloat {
        layoutDirection == .rightToLeft ? width - coordinate : coordinate
    }
}
