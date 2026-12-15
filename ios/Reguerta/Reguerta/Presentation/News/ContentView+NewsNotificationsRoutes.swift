import SwiftUI

struct NewsListRouteView: View {
    @Environment(\.reguertaMotionPolicy) private var motionPolicy

    let tokens: ReguertaDesignTokens
    let viewModel: NewsNotificationsFeatureViewModel
    let loadNewsImageData: @Sendable (URL) async throws -> Data
    let newsMetaText: (NewsArticle) -> String
    let onCreateNews: () -> Void
    let onEditNews: () -> Void

    var body: some View {
        ZStack(alignment: .bottom) {
            ScrollViewReader { proxy in
                ScrollView(.vertical, showsIndicators: false) {
                    LazyVStack(alignment: .leading, spacing: tokens.spacing.lg) {
                        if viewModel.isLoadingNews, viewModel.newsFeed.isEmpty {
                            reguertaCard {
                                Text(LocalizedStringKey(AccessL10nKey.newsLoading))
                                    .font(tokens.typography.bodySecondary)
                            }
                        } else if viewModel.newsFeed.isEmpty {
                            feedNoticeCard(LocalizedStringKey(AccessL10nKey.newsEmptyState), tokens: tokens)
                        } else {
                            ForEach(Array(viewModel.newsFeed.enumerated()), id: \.element.id) { index, article in
                                NewsArticleCardView(
                                    tokens: tokens,
                                    article: article,
                                    index: index,
                                    isAdmin: viewModel.canPublishNews,
                                    canManageSavedNews: viewModel.canManageSavedNews && !viewModel.isLoadingNews,
                                    isHighlighted: viewModel.highlightedNewsId == article.id,
                                    loadNewsImageData: loadNewsImageData,
                                    newsMetaText: newsMetaText,
                                    onEditNews: editNews,
                                    onChangeNewsPublication: requestNewsPublicationChange,
                                    onDeleteNews: requestNewsDeletion
                                )
                                .id(article.id)
                            }
                        }
                    }
                    .padding(.bottom, tokens.spacing.sm)
                    .animation(
                        motionPolicy.materialAnimation(.easeInOut(duration: tokens.motion.standardDuration)),
                        value: viewModel.newsFeed.map(\.id)
                    )
                }
                .onChange(of: viewModel.highlightedNewsId) { _, newsId in
                    guard let newsId else { return }
                    withAnimation(
                        motionPolicy.materialAnimation(.easeInOut(duration: tokens.motion.standardDuration))
                    ) {
                        proxy.scrollTo(newsId, anchor: .center)
                    }
                }
            }

        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if viewModel.canPublishNews {
                reguertaFloatingActionButton(LocalizedStringKey(AccessL10nKey.newsCreateAction)) {
                    createNews()
                }
            }
        }
        .scrollDismissesKeyboard(.interactively)
    }

    private func createNews() {
        if viewModel.startCreatingNews() {
            onCreateNews()
        }
    }

    private func editNews(_ newsId: String) {
        if viewModel.startEditingNews(newsId: newsId) {
            onEditNews()
        }
    }

    private func requestNewsDeletion(_ newsId: String) {
        viewModel.requestNewsDeletion(newsId: newsId)
    }

    private func requestNewsPublicationChange(_ newsId: String) {
        viewModel.requestNewsPublicationChange(newsId: newsId)
    }
}

private struct NewsArticleCardView: View {
    private enum Layout {
        static let imageSize: CGFloat = 112
    }

    let tokens: ReguertaDesignTokens
    let article: NewsArticle
    let index: Int
    let isAdmin: Bool
    let canManageSavedNews: Bool
    let isHighlighted: Bool
    let loadNewsImageData: @Sendable (URL) async throws -> Data
    let newsMetaText: (NewsArticle) -> String
    let onEditNews: (String) -> Void
    let onChangeNewsPublication: (String) -> Void
    let onDeleteNews: (String) -> Void

    var body: some View {
        reguertaListItemCard(isHighlighted: isHighlighted) {
            VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                HomeLatestNewsRowView(
                    tokens: tokens,
                    item: HomeLatestNewsItemPresentation(
                        article: article,
                        index: index,
                        metadataText: newsMetaText(article),
                        statusText: article.active ? nil : l10n(AccessL10nKey.newsInactiveBadge),
                        bodyLineLimit: nil,
                        titleAccessibilityIdentifierPrefix: "news.list.article",
                        cardAccessibilityIdentifierPrefix: "news.list.articleCard"
                    ),
                    imageSize: Layout.imageSize,
                    loadNewsImageData: loadNewsImageData
                )

                if isAdmin {
                    HStack(spacing: tokens.spacing.sm) {
                        Spacer()
                        ReguertaListActionIconButton(
                            systemImageName: "pencil",
                            accessibilityLabel: l10n(AccessL10nKey.newsEditAction),
                            backgroundColor: tokens.colors.actionPrimary,
                            foregroundColor: tokens.colors.actionOnPrimary,
                            isEnabled: canManageSavedNews,
                            action: { onEditNews(article.id) }
                        )

                        ReguertaListActionIconButton(
                            systemImageName: article.active ? "archivebox" : "arrow.uturn.backward",
                            accessibilityLabel: l10n(
                                article.active ? AccessL10nKey.newsArchiveTitle : AccessL10nKey.newsRestoreTitle
                            ),
                            backgroundColor: article.active
                                ? tokens.colors.archiveActionBackground
                                : tokens.colors.feedbackWarning,
                            foregroundColor: article.active
                                ? tokens.colors.archiveActionForeground
                                : tokens.colors.surfacePrimary,
                            isEnabled: canManageSavedNews,
                            action: { onChangeNewsPublication(article.id) }
                        )

                        ReguertaListActionIconButton(
                            systemImageName: "trash",
                            accessibilityLabel: l10n(AccessL10nKey.newsDeleteAction),
                            backgroundColor: tokens.colors.feedbackError,
                            foregroundColor: tokens.colors.feedbackOnError,
                            isEnabled: canManageSavedNews,
                            action: { onDeleteNews(article.id) }
                        )
                        Spacer().frame(width: tokens.spacing.md)
                    }
                }
            }
            .padding(tokens.spacing.lg)
        }
    }
}

struct NewsEditorRouteView: View {
    let tokens: ReguertaDesignTokens
    let viewModel: NewsNotificationsFeatureViewModel

    private var multilineEditorMinimumHeight: CGFloat { tokens.layout.minimumTouchTarget * 4 }

    private var saveActionKey: String {
        if viewModel.isSavingNews {
            return AccessL10nKey.newsSaveActionSaving
        }
        return viewModel.editingNewsId == nil
            ? AccessL10nKey.newsSaveActionCreate
            : AccessL10nKey.newsSaveActionUpdate
    }

    private var isSaveActionEnabled: Bool {
        guard viewModel.activeNewsMutationOperationId == nil, !viewModel.isUploadingNewsImage else { return false }
        guard viewModel.editingNewsId == nil else { return true }
        let draft = viewModel.newsDraft.normalized
        return !draft.title.isEmpty && !draft.body.isEmpty
    }

    private var newsTitle: Binding<String> {
        Binding(
            get: { viewModel.newsDraft.title },
            set: { value in
                viewModel.updateNewsDraft { draft in
                    draft.title = value
                }
            }
        )
    }

    private var newsBody: Binding<String> {
        Binding(
            get: { viewModel.newsDraft.body },
            set: { value in
                viewModel.updateNewsDraft { draft in
                    draft.body = value
                }
            }
        )
    }

    var body: some View {
        let editor = viewModel.captureNewsMutationEditorOwnership()
        let routeRevision = viewModel.newsFeedbackRouteRevision
        ZStack(alignment: .bottom) {
            ScrollView(.vertical, showsIndicators: false) {
                VStack(alignment: .leading, spacing: tokens.spacing.md) {
                    reguertaInputField(
                        LocalizedStringKey(AccessL10nKey.newsFieldTitle),
                        text: newsTitle,
                        isEnabled: !viewModel.isSavingNews,
                        showsClearAction: true,
                        textInputAutocapitalization: .sentences,
                        autocorrectionDisabled: false
                    )

                    Text(LocalizedStringKey(AccessL10nKey.newsFieldBody))
                        .font(tokens.typography.label)
                        .foregroundStyle(tokens.colors.textSecondary)
                        .padding(.top, tokens.spacing.sm)
                    TextEditor(text: newsBody)
                        .disabled(viewModel.isSavingNews)
                        .font(tokens.typography.body)
                        .foregroundStyle(viewModel.isSavingNews ? tokens.colors.textSecondary : Color.primary)
                        .frame(minHeight: multilineEditorMinimumHeight)
                        .padding(tokens.spacing.sm)
                        .background(tokens.colors.surfaceSecondary)
                        .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
                        .accessibilityLabel(Text(LocalizedStringKey(AccessL10nKey.newsFieldBody)))

                    Text(LocalizedStringKey(AccessL10nKey.newsFieldImageHint))
                        .font(tokens.typography.bodySecondary)
                        .foregroundStyle(tokens.colors.textSecondary)
                        .padding(.top, tokens.spacing.sm)

                    ReguertaImagePickerField(
                        tokens: tokens,
                        imageURLString: viewModel.newsDraft.urlImage,
                        isUploading: viewModel.isUploadingNewsImage,
                        placeholderSystemImage: "photo",
                        subtitleKey: nil,
                        onPickImageData: { uploadNewsImage($0, editor: editor, routeRevision: routeRevision) },
                        onClearImage: viewModel.clearNewsImage,
                        onImageSelectionFailed: viewModel.reportImageSelectionFailed,
                        onCameraPermissionDenied: viewModel.reportCameraPermissionDenied,
                        onCameraUnavailable: viewModel.reportCameraUnavailable,
                        usesIconControls: true,
                        overlaysControlsOnImage: true,
                        centersOverlayActions: true,
                        previewSize: 144,
                        usesFitPreview: true,
                        selectsImageOnPreviewTap: true
                    )

                }
                .padding(.bottom, tokens.spacing.sm)
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            reguertaFloatingActionButton(
                LocalizedStringKey(saveActionKey),
                isEnabled: isSaveActionEnabled,
                isLoading: viewModel.isSavingNews,
                action: saveNews
            )
        }
        .scrollDismissesKeyboard(.interactively)
    }

    private func uploadNewsImage(
        _ imageData: Data,
        editor: NewsNotificationsFeatureViewModel.NewsMutationEditorOwnership,
        routeRevision: UInt64
    ) {
        Task {
            guard viewModel.captureAuthorizedSessionContext() != nil, viewModel.ownsNewsEditor(editor),
                  viewModel.newsFeedbackRouteRevision == routeRevision else { return }
            await viewModel.uploadNewsImage(imageData)
        }
    }

    private func saveNews() {
        Task {
            _ = await viewModel.saveNews()
        }
    }
}

struct NotificationEditorRouteView: View {
    let tokens: ReguertaDesignTokens
    let viewModel: NewsNotificationsFeatureViewModel

    private var multilineEditorMinimumHeight: CGFloat { tokens.layout.minimumTouchTarget * 4 }

    private var sendActionKey: String {
        viewModel.isSendingNotification
            ? AccessL10nKey.notificationsSendActionSending
            : AccessL10nKey.notificationsSendActionSend
    }

    private var notificationTitle: Binding<String> {
        Binding(
            get: { viewModel.notificationDraft.title },
            set: { value in
                viewModel.updateNotificationDraft { draft in
                    draft.title = value
                }
            }
        )
    }

    private var notificationBody: Binding<String> {
        Binding(
            get: { viewModel.notificationDraft.body },
            set: { value in
                viewModel.updateNotificationDraft { draft in
                    draft.body = value
                }
            }
        )
    }

    private var notificationAudience: Binding<NotificationAudience> {
        Binding(
            get: { viewModel.notificationDraft.audience },
            set: { value in
                viewModel.updateNotificationDraft { draft in
                    draft.audience = value
                }
            }
        )
    }

    var body: some View {
        ZStack(alignment: .bottom) {
            ScrollView(.vertical, showsIndicators: false) {
                VStack(alignment: .leading, spacing: tokens.spacing.md) {
                    reguertaInputField(
                        LocalizedStringKey(AccessL10nKey.notificationsFieldTitle),
                        text: notificationTitle,
                        showsClearAction: true,
                        textInputAutocapitalization: .sentences,
                        autocorrectionDisabled: false
                    )

                    Text(LocalizedStringKey(AccessL10nKey.notificationsFieldBody))
                        .font(tokens.typography.label)
                        .foregroundStyle(tokens.colors.textSecondary)
                        .padding(.top, tokens.spacing.sm)
                    TextEditor(text: notificationBody)
                        .font(tokens.typography.body)
                        .frame(minHeight: multilineEditorMinimumHeight)
                        .padding(tokens.spacing.sm)
                        .background(tokens.colors.surfaceSecondary)
                        .clipShape(RoundedRectangle(cornerRadius: tokens.radius.sm))
                        .accessibilityLabel(Text(LocalizedStringKey(AccessL10nKey.notificationsFieldBody)))

                    NotificationAudiencePicker(tokens: tokens, selection: notificationAudience)
                        .padding(.top, tokens.spacing.sm)
                }
                .padding(.bottom, tokens.spacing.sm)
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            reguertaFloatingActionButton(
                LocalizedStringKey(sendActionKey),
                isEnabled: viewModel.isNotificationSendEnabled,
                action: sendNotification
            )
        }
        .scrollDismissesKeyboard(.interactively)
    }

    private func sendNotification() {
        Task {
            _ = await viewModel.sendNotification()
        }
    }
}
