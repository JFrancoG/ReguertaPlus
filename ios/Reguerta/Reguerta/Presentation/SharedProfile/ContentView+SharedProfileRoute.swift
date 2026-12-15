import SwiftUI
import ImageIO

struct SharedProfileHubRoute: View {
    @Environment(\.reguertaMotionPolicy) private var motionPolicy

    let tokens: ReguertaDesignTokens
    let session: AuthorizedSession
    let viewModel: SharedProfileFeatureViewModel
    let displayName: (String) -> String

    @State private var profilePhotoOrientations: [String: SharedProfilePhotoOrientation] = [:]
    @State private var detailViewportWidth: CGFloat = 0
    @FocusState private var isFamilyNameFocused: Bool
    @FocusState private var isAboutFocused: Bool

    @ScaledMetric(relativeTo: .body) private var listAvatarSize: CGFloat = 64
    @ScaledMetric(relativeTo: .title3) private var editorImagePreviewSize: CGFloat = 160
    @ScaledMetric(relativeTo: .title2) private var carouselAvatarSize: CGFloat = 184
    @ScaledMetric(relativeTo: .body) private var portraitPhotoWidth: CGFloat = 132
    @ScaledMetric(relativeTo: .subheadline) private var minimumDescriptionWidth: CGFloat = 144
    @ScaledMetric(relativeTo: .body) private var detailPlaceholderSize: CGFloat = 96
    private var maximumProfilePhotoWidth: CGFloat { 240 }
    private var carouselCardMaximumWidth: CGFloat { 300 }
    private var carouselCardWidthFraction: CGFloat { 0.82 }

    private var ownProfile: SharedProfile? {
        viewModel.profiles.first { $0.userId == session.member.id }
    }

    private var ownProfileExists: Bool {
        ownProfile != nil
    }

    private var isEditorFocused: Bool { isFamilyNameFocused || isAboutFocused }

    private var hasProfileChanges: Bool {
        viewModel.draft.normalized != (ownProfile?.toDraft().normalized ?? SharedProfileDraft())
    }

    private var sortedProfiles: [SharedProfile] {
        viewModel.profiles.sorted { displayName($0.userId) < displayName($1.userId) }
    }

    private func sharedProfileListName(_ profile: SharedProfile) -> String {
        profile.familyNames.isEmpty ? displayName(profile.userId) : profile.familyNames
    }

    private var familyNamesBinding: Binding<String> {
        Binding(
            get: { viewModel.draft.familyNames },
            set: { newValue in
                var updatedDraft = viewModel.draft
                updatedDraft.familyNames = newValue
                viewModel.updateDraft(updatedDraft)
            }
        )
    }

    private var aboutBinding: Binding<String> {
        Binding(
            get: { viewModel.draft.about },
            set: { newValue in
                var updatedDraft = viewModel.draft
                updatedDraft.about = newValue
                viewModel.updateDraft(updatedDraft)
            }
        )
    }

    private func localizedKey(_ key: String) -> LocalizedStringKey { LocalizedStringKey(key) }

    var body: some View {
        switch viewModel.profileDestination {
        case .editor:
            editorView
        case let .detail(_, carouselStartID):
            if let selectedProfile = viewModel.selectedDetailProfile {
                detailView(for: selectedProfile)
            } else {
                carouselView(startingAt: carouselStartID)
            }
        case let .carousel(startingAt):
            carouselView(startingAt: startingAt)
        case .list:
            listView
        }
    }

    private var listView: some View {
        ZStack(alignment: .bottom) {
            ScrollView(.vertical, showsIndicators: false) {
                VStack(alignment: .leading, spacing: tokens.spacing.xl) {
                    Text(localizedKey(AccessL10nKey.profileSharedHubSubtitle))
                        .font(tokens.typography.bodySecondary)
                        .foregroundStyle(tokens.colors.textSecondary)

                    VStack(alignment: .leading, spacing: tokens.spacing.md) {
                        if viewModel.isLoading {
                            Text(localizedKey(AccessL10nKey.profileSharedLoading))
                                .font(tokens.typography.bodySecondary)
                        } else if viewModel.showsEmptyProfileList {
                            Text(localizedKey(AccessL10nKey.profileSharedEmpty))
                                .font(tokens.typography.body)
                                .foregroundStyle(tokens.colors.textPrimary)
                                .fixedSize(horizontal: false, vertical: true)
                                .padding(tokens.spacing.lg)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(
                                    tokens.colors.surfaceSecondary,
                                    in: RoundedRectangle(cornerRadius: tokens.radius.md, style: .circular)
                                )
                        } else {
                            ForEach(sortedProfiles) { profile in
                                Button {
                                    viewModel.profileDestination = .carousel(startingAt: profile.userId)
                                } label: {
                                    HStack(spacing: tokens.spacing.md) {
                                        profileAvatar(profile, size: listAvatarSize, cornerRadius: tokens.radius.sm)
                                            .accessibilityHidden(true)
                                        Text(sharedProfileListName(profile))
                                            .font(tokens.typography.bodySecondary.weight(.semibold))
                                            .foregroundStyle(tokens.colors.textPrimary)
                                            .lineLimit(2)
                                            .frame(maxWidth: .infinity, alignment: .leading)
                                    }
                                    .padding(tokens.spacing.sm + 2)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .background(tokens.colors.actionPrimary.opacity(0.15))
                                    .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
                                }
                                .buttonStyle(.plain)
                                .accessibilityElement(children: .combine)
                                .accessibilityAddTraits(.isButton)
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.bottom, tokens.spacing.sm)
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            reguertaFloatingActionButton(
                localizedKey(AccessL10nKey.profileSharedActionViewMyProfile),
                isEnabled: !viewModel.isLoading
            ) {
                guard !viewModel.isLoading, viewModel.profileDestination == .list else { return }
                viewModel.profileDestination = .editor
            }
        }
    }

    private func carouselView(startingAt startID: String) -> some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: tokens.spacing.lg) {
                Text(localizedKey(AccessL10nKey.profileSharedCommunityTitle))
                    .font(tokens.typography.titleCard)

                ScrollViewReader { proxy in
                    ScrollView(.horizontal, showsIndicators: false) {
                        LazyHStack(alignment: .top, spacing: tokens.spacing.md) {
                            ForEach(sortedProfiles) { profile in
                                Button {
                                    viewModel.profileDestination = .detail(
                                        userID: profile.userId,
                                        carouselStartID: startID
                                    )
                                } label: {
                                    sharedProfileCarouselCard(profile)
                                }
                                .buttonStyle(.plain)
                                .accessibilityElement(children: .combine)
                                .accessibilityAddTraits(.isButton)
                                .id(profile.userId)
                            }
                        }
                        .padding(.vertical, tokens.spacing.xs)
                    }
                    .onAppear {
                        scrollCarousel(proxy, startingAt: startID)
                    }
                    .onChange(of: startID) { _, newStartID in
                        scrollCarousel(proxy, startingAt: newStartID)
                    }
                }

            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.bottom, tokens.spacing.lg)
        }
    }

    private func detailView(for profile: SharedProfile) -> some View {
        ScrollView(.vertical, showsIndicators: false) {
            sharedProfileDetailContent(profile)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.bottom, tokens.spacing.lg)
        }
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { detailViewportWidth = $0 }
        .task(id: profile.photoUrl) {
            await updateProfilePhotoOrientation(for: profile)
        }
    }

    private var editorView: some View {
        let ownership = viewModel.profileEditorOwnership
        return VStack(spacing: 0) {
            ScrollView(.vertical, showsIndicators: false) {
                VStack(alignment: .leading, spacing: tokens.spacing.xl) {
                    reguertaInputField(
                        localizedKey(AccessL10nKey.profileSharedFamilyNamesLabel),
                        text: familyNamesBinding,
                        textInputAutocapitalization: .words,
                        autocorrectionDisabled: false
                    )
                    .focused($isFamilyNameFocused)

                    ReguertaImagePickerField(
                        tokens: tokens,
                        imageURLString: viewModel.draft.photoUrl,
                        isUploading: viewModel.isUploadingImage,
                        placeholderSystemImage: "person.fill",
                        subtitleKey: nil,
                        onPickImageData: { imageData in
                            guard let ownership else { return }
                            Task { await viewModel.uploadImage(imageData, from: ownership) }
                        },
                        onClearImage: viewModel.clearImage,
                        onImageSelectionFailed: viewModel.reportImageSelectionFailed,
                        onCameraPermissionDenied: viewModel.reportCameraPermissionDenied,
                        onCameraUnavailable: viewModel.reportCameraUnavailable,
                        usesIconControls: true,
                        centersActionsBelowImage: true,
                        previewSize: min(editorImagePreviewSize, maximumProfilePhotoWidth),
                        usesFitPreview: true,
                        controlSize: tokens.layout.minimumTouchTarget,
                        sourceHost: profileImageSourceHost
                    )

                    aboutField
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.bottom, tokens.spacing.sm)
            }
            .scrollDismissesKeyboard(.interactively)

            if !isEditorFocused {
                reguertaFloatingActionButton(
                    localizedKey(
                        viewModel.isSaving
                        ? AccessL10nKey.profileSharedActionSaving
                        : (ownProfileExists
                            ? AccessL10nKey.profileSharedActionSave
                            : AccessL10nKey.profileSharedActionCreate)
                    ),
                    isEnabled: hasProfileChanges && !viewModel.isSaving && !viewModel.isUploadingImage
                ) {
                    let routeRevision = viewModel.profileRouteRevision
                    Task {
                        await viewModel.saveProfileFromEditor(routeRevision: routeRevision)
                    }
                }
                .transition(motionPolicy.reducesMotion ? .identity : .move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(
            motionPolicy.materialAnimation(.easeInOut(duration: tokens.motion.quickDuration)), value: isEditorFocused
        )
    }

    private var aboutField: some View {
        let shape = RoundedRectangle(cornerRadius: tokens.radius.sm)
        let label = localizedKey(AccessL10nKey.profileSharedAboutLabel)
        return VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text(label)
                .font(tokens.typography.label)
                .foregroundStyle(tokens.colors.textSecondary)
                .accessibilityHidden(true)
            TextField("", text: aboutBinding, axis: .vertical)
                .textFieldStyle(.plain)
                .font(tokens.typography.body)
                .foregroundStyle(tokens.colors.textPrimary)
                .lineLimit(6...)
                .focused($isAboutFocused)
                .padding(tokens.spacing.sm)
                .background(Color(uiColor: .systemBackground), in: shape)
                .overlay {
                    shape.strokeBorder(tokens.colors.textSecondary, lineWidth: 1)
                        .allowsHitTesting(false)
                }
                .accessibilityLabel(Text(label))
        }
    }

    private var profileImageSourceHost: ReguertaImageSourceHost {
        let ownership = viewModel.profileEditorOwnership
        return ReguertaImageSourceHost(
            selectedRequestID: viewModel.selectedProfileImageSourceRequestID,
            isCurrent: { ownership != nil && viewModel.profileEditorOwnership == ownership },
            request: {
                guard let ownership, viewModel.requestProfileImageSource(ownership: ownership) else { return }
                isFamilyNameFocused = false
                isAboutFocused = false
            },
            takeSelection: viewModel.takeProfileImageSourceSelection(id:)
        )
    }

    private func scrollCarousel(_ proxy: ScrollViewProxy, startingAt startID: String) {
        withAnimation(motionPolicy.materialAnimation(.easeInOut(duration: tokens.motion.standardDuration))) {
            proxy.scrollTo(startID, anchor: .center)
        }
    }

    private func updateProfilePhotoOrientation(for profile: SharedProfile) async {
        guard
            profilePhotoOrientations[profile.userId] == nil,
            let orientation = await SharedProfilePhotoOrientationResolver.orientation(for: profile.photoUrl)
        else {
            return
        }
        await MainActor.run {
            profilePhotoOrientations[profile.userId] = orientation
        }
    }
}

private extension SharedProfileHubRoute {
    func sharedProfileCarouselCard(_ profile: SharedProfile) -> some View {
        VStack(alignment: .center, spacing: tokens.spacing.md) {
            Text(sharedProfileListName(profile))
                .font(tokens.typography.titleCard.weight(.semibold))
                .foregroundStyle(tokens.colors.textPrimary)
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .frame(maxWidth: .infinity)

            profileAvatar(profile, size: carouselAvatarSize, cornerRadius: tokens.radius.sm)
                .accessibilityHidden(true)

            if !profile.about.isEmpty {
                Text(profile.about)
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textPrimary)
                    .lineLimit(5)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }

            Spacer(minLength: 0)
        }
        .padding(tokens.spacing.lg)
        .containerRelativeFrame(.horizontal) { length, _ in
            min(length * carouselCardWidthFraction, carouselCardMaximumWidth)
        }
        .background(tokens.colors.actionPrimary.opacity(0.15))
        .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
    }

    @ViewBuilder func sharedProfileDetailContent(_ profile: SharedProfile) -> some View {
        let orientation = profilePhotoOrientations[profile.userId] ?? .landscape
        let hasPhoto = profile.photoUrl?.isEmpty == false

        if hasPhoto, orientation == .portrait {
            let photoWidth = min(portraitPhotoWidth, detailViewportWidth, maximumProfilePhotoWidth)
            let fitsHorizontally = detailViewportWidth >= photoWidth + tokens.spacing.md + minimumDescriptionWidth
            let layout = fitsHorizontally
                ? AnyLayout(HStackLayout(alignment: .top, spacing: tokens.spacing.md))
                : AnyLayout(VStackLayout(alignment: .leading, spacing: tokens.spacing.md))
            layout {
                sharedProfileDetailPhoto(profile, maximumPlaceholderWidth: photoWidth)
                    .frame(width: photoWidth)
                SharedProfileDetailText(profile: profile, tokens: tokens)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        } else {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                if hasPhoto {
                    sharedProfileDetailPhoto(profile)
                        .frame(maxWidth: .infinity)
                }
                SharedProfileDetailText(profile: profile, tokens: tokens)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    @ViewBuilder
    func sharedProfileDetailPhoto(_ profile: SharedProfile, maximumPlaceholderWidth: CGFloat = .infinity) -> some View {
        if let rawURL = profile.photoUrl, let url = URL(string: rawURL), !rawURL.isEmpty {
            AsyncImage(url: url) { phase in
                if case let .success(image) = phase {
                    image
                        .resizable()
                        .scaledToFit()
                        .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
                } else {
                    let placeholderSize = min(detailPlaceholderSize, maximumPlaceholderWidth)
                    avatarPlaceholder(size: placeholderSize, cornerRadius: tokens.radius.sm)
                }
            }
        }
    }

    @ViewBuilder
    func profileAvatar(_ profile: SharedProfile, size: CGFloat, cornerRadius: CGFloat? = nil) -> some View {
        let resolvedCornerRadius = cornerRadius ?? size / 2
        if let rawURL = profile.photoUrl, let url = URL(string: rawURL), !rawURL.isEmpty {
            AsyncImage(url: url) { phase in
                switch phase {
                case .empty:
                    avatarPlaceholder(size: size, cornerRadius: resolvedCornerRadius)
                case .success(let image):
                    image.resizable().scaledToFit()
                        .frame(width: size, height: size)
                        .clipShape(RoundedRectangle(cornerRadius: resolvedCornerRadius))
                case .failure:
                    avatarPlaceholder(size: size, cornerRadius: resolvedCornerRadius)
                @unknown default:
                    avatarPlaceholder(size: size, cornerRadius: resolvedCornerRadius)
                }
            }
        } else {
            avatarPlaceholder(size: size, cornerRadius: resolvedCornerRadius)
        }
    }

    func avatarPlaceholder(size: CGFloat, cornerRadius: CGFloat) -> some View {
        SharedProfileAvatarPlaceholder(tokens: tokens, size: size, cornerRadius: cornerRadius)
    }
}

private struct SharedProfileAvatarPlaceholder: View {
    let tokens: ReguertaDesignTokens
    let size: CGFloat
    let cornerRadius: CGFloat

    var body: some View {
        RoundedRectangle(cornerRadius: cornerRadius)
            .fill(tokens.colors.actionPrimary.opacity(0.14))
            .frame(width: size, height: size)
            .overlay {
                Image(systemName: "person.fill")
                    .font(.system(size: size * 0.39, weight: .semibold))
                    .foregroundStyle(tokens.colors.actionPrimary)
            }
    }
}

private enum SharedProfilePhotoOrientation {
    case landscape
    case portrait
}

private struct SharedProfileDetailText: View {
    let profile: SharedProfile
    let tokens: ReguertaDesignTokens

    var body: some View {
        if !profile.about.isEmpty {
            Text(profile.about)
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textPrimary)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

private enum SharedProfilePhotoOrientationResolver {
    static func orientation(for rawURL: String?) async -> SharedProfilePhotoOrientation? {
        guard
            let rawURL,
            let url = URL(string: rawURL),
            !rawURL.isEmpty
        else {
            return nil
        }

        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            guard
                let source = CGImageSourceCreateWithData(data as CFData, nil),
                let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
                let width = (properties[kCGImagePropertyPixelWidth] as? NSNumber)?.doubleValue,
                let height = (properties[kCGImagePropertyPixelHeight] as? NSNumber)?.doubleValue,
                width > 0,
                height > 0
            else {
                return nil
            }
            return width >= height ? .landscape : .portrait
        } catch {
            return .landscape
        }
    }
}
