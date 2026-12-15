import Foundation
import Observation

@MainActor
@Observable
final class SharedProfileFeatureViewModel {
    @ObservationIgnored let sessionViewModel: SessionViewModel
    @ObservationIgnored let feedbackCenter: GlobalFeedbackCenter
    @ObservationIgnored let sharedProfileRepository: any SharedProfileRepository
    @ObservationIgnored let imagePipelineManager: any ImagePipelineManager
    @ObservationIgnored let nowMillisProvider: @MainActor @Sendable () -> Int64

    var profiles: [SharedProfile] = []
    var draft = SharedProfileDraft()
    var isLoading = false
    private(set) var hasSuccessfulProfileRead = false
    var isSaving = false
    var isUploadingImage = false
    var isDeleting = false
    var currentSession: AuthorizedSession?
    var currentMember: Member?
    var profileDestination: SharedProfileDestination = .list {
        didSet {
            guard oldValue != profileDestination else { return }
            profileRouteRevision &+= 1
            pendingProfileDeletion = nil
            profileFeedbackDialog = nil
            profileImageSourceRequest = nil
        }
    }
    var profileRouteRevision: UInt64 = 0
    var pendingProfileDeletion: SharedProfileDeletionRequest?
    var profileFeedbackDialog: SharedProfileFeedbackDialog?
    var profileImageSourceRequest: SharedProfileImageSourceRequest?
    var editorRevision: UInt64 = 0
    var profilesRevision: UInt64 = 0
    var sessionIdentityEpoch: UInt64 = 0
    var activeRefreshOperationId: UInt64?
    var nextRefreshOperationId: UInt64 = 0
    var activeMutationOperationId: UInt64?
    var nextMutationOperationId: UInt64 = 0
    var activeUploadOperationId: UInt64?
    var nextUploadOperationId: UInt64 = 0

    var currentMemberId: String? {
        currentMember?.id
    }

    var authorizedProfileMemberID: String? {
        authorizedSessionContext?.session.member.id
    }

    init(
        sessionViewModel: SessionViewModel,
        feedbackCenter: GlobalFeedbackCenter = GlobalFeedbackCenter(),
        sharedProfileRepository: any SharedProfileRepository,
        imagePipelineManager: any ImagePipelineManager,
        nowMillisProvider: @escaping @MainActor @Sendable () -> Int64
    ) {
        self.sessionViewModel = sessionViewModel
        self.feedbackCenter = feedbackCenter
        self.sharedProfileRepository = sharedProfileRepository
        self.imagePipelineManager = imagePipelineManager
        self.nowMillisProvider = nowMillisProvider
    }
}

extension SharedProfileFeatureViewModel {
    var showsEmptyProfileList: Bool { !isLoading && hasSuccessfulProfileRead && profiles.isEmpty }

    func handleSessionModeChange(_ mode: SessionMode) {
        switch mode {
        case .authorized(let session):
            let identityChanged = !storedContextMatches(session)
            if identityChanged {
                sessionIdentityEpoch &+= 1
                resetProfileState()
            }
            currentSession = session
            currentMember = session.member
            Task { await refreshProfiles(recoversInitialFailure: true) }
        case .signedOut, .unauthorized:
            sessionIdentityEpoch &+= 1
            currentSession = nil
            currentMember = nil
            resetProfileState()
        }
    }

    func refreshProfiles(recoversInitialFailure: Bool = false) async {
        guard let context = authorizedSessionContext else {
            resetProfileState()
            return
        }
        await loadProfiles(
            operationId: beginRefreshOperation(),
            context: context,
            recoversInitialFailure: recoversInitialFailure,
            from: nil
        )
    }

    @discardableResult
    func requestProfileListRefresh() -> Task<Void, Never>? {
        guard let context = authorizedSessionContext, let ownership = profileListOwnership else { return nil }
        let operationId = beginRefreshOperation()
        return Task {
            await loadProfiles(
                operationId: operationId,
                context: context,
                recoversInitialFailure: false,
                from: ownership
            )
        }
    }

    private func loadProfiles(
        operationId: UInt64,
        context: SessionContext,
        recoversInitialFailure: Bool,
        from ownership: SharedProfileRouteOwnership?
    ) async {
        defer { finishRefreshOperation(operationId) }
        guard isCurrentRefresh(operationId, context: context),
              ownership == nil || ownership == profileListOwnership else { return }
        let refreshEditorRevision = editorRevision
        let refreshProfilesRevision = profilesRevision

        do {
            let fetchedProfiles = try await performInitialLoadWithRecovery(
                enabled: recoversInitialFailure,
                shouldRetry: { self.isCurrentRefresh(operationId, context: context) },
                operation: {
                    try await sharedProfileRepository.allSharedProfiles(
                        environment: context.session.environment
                    )
                }
            )
            try Task.checkCancellation()
            guard isCurrentRefresh(operationId, context: context) else { return }
            hasSuccessfulProfileRead = true
            if profilesRevision == refreshProfilesRevision {
                applyProfiles(
                    fetchedProfiles,
                    currentMemberId: context.session.member.id,
                    updatesDraft: editorRevision == refreshEditorRevision
                )
            }
        } catch is CancellationError {
            return
        } catch {
            if !Task.isCancelled, isCurrentRefresh(operationId, context: context) {
                hasSuccessfulProfileRead = false
                reportProfileFailure(.loadFailed, fallbackKey: AccessL10nKey.feedbackUnableLoadData, from: ownership)
            }
        }
    }

    func updateDraft(_ draft: SharedProfileDraft) {
        self.draft = draft
        editorRevision += 1
    }

    func saveProfile(from ownership: SharedProfileRouteOwnership? = nil) async -> Bool {
        guard let context = authorizedSessionContext else { return false }
        guard activeMutationOperationId == nil,
              activeUploadOperationId == nil,
              !isSaving,
              !isDeleting,
              !isUploadingImage else {
            return false
        }

        let normalizedDraft = draft.normalized
        guard normalizedDraft.hasVisibleContent else {
            feedbackCenter.show(AccessL10nKey.feedbackSharedProfileContentRequired)
            return false
        }
        guard !Task.isCancelled else { return false }

        let saveEditorRevision = editorRevision
        let mutationOperationId = beginMutationOperation(isDelete: false)
        defer { finishMutationOperation(mutationOperationId) }

        let savedProfile: SharedProfile
        do {
            savedProfile = try await sharedProfileRepository.upsert(
                profile: SharedProfile(
                    userId: context.session.member.id,
                    familyNames: normalizedDraft.familyNames,
                    photoUrl: normalizedDraft.persistedPhotoUrl,
                    about: normalizedDraft.about,
                    updatedAtMillis: nowMillisProvider()
                ),
                environment: context.session.environment
            )
        } catch is CancellationError {
            return false
        } catch {
            if isCurrentEditor(context, revision: saveEditorRevision) {
                reportProfileFailure(
                    .saveFailed(editorRevision: saveEditorRevision),
                    fallbackKey: AccessL10nKey.feedbackUnableSaveChanges,
                    from: ownership
                )
            }
            return false
        }

        guard isCurrentSession(context) else { return false }
        upsertLocalProfile(savedProfile)
        guard editorRevision == saveEditorRevision else { return false }
        draft = savedProfile.toDraft()
        editorRevision += 1
        return true
    }

    func deleteProfile(from ownership: SharedProfileRouteOwnership? = nil) async -> Bool {
        guard let context = authorizedSessionContext else { return false }
        guard activeMutationOperationId == nil,
              activeUploadOperationId == nil,
              !isSaving,
              !isDeleting,
              !isUploadingImage else {
            return false
        }
        guard !Task.isCancelled else { return false }

        let deleteEditorRevision = editorRevision
        let mutationOperationId = beginMutationOperation(isDelete: true)
        defer { finishMutationOperation(mutationOperationId) }

        let deleted: Bool
        do {
            deleted = try await sharedProfileRepository.deleteSharedProfile(
                userId: context.session.member.id,
                environment: context.session.environment
            )
        } catch is CancellationError {
            return false
        } catch {
            if isCurrentSession(context) {
                reportProfileFailure(
                    .deletionFailed,
                    fallbackKey: AccessL10nKey.feedbackSharedProfileDeleteFailed,
                    from: ownership
                )
            }
            return false
        }
        guard deleted, isCurrentSession(context) else {
            if isCurrentSession(context) {
                reportProfileFailure(
                    .deletionFailed,
                    fallbackKey: AccessL10nKey.feedbackSharedProfileDeleteFailed,
                    from: ownership
                )
            }
            return false
        }

        profiles.removeAll { $0.userId == context.session.member.id }
        profilesRevision += 1
        if editorRevision == deleteEditorRevision {
            draft = SharedProfileDraft()
            editorRevision += 1
        }
        if ownership == nil {
            feedbackCenter.show(AccessL10nKey.feedbackSharedProfileDeleted)
        }
        return true
    }

    func uploadImage(_ imageData: Data, from ownership: SharedProfileRouteOwnership? = nil) async {
        guard let context = authorizedSessionContext, !Task.isCancelled, visibleProfileFeedbackDialog == nil else {
            return
        }
        guard ownership == nil || ownership == profileEditorOwnership else { return }
        guard activeUploadOperationId == nil, activeMutationOperationId == nil,
              !isUploadingImage, !isSaving, !isDeleting else { return }

        let uploadOwnership = ownership ?? profileEditorOwnership
        let uploadEditorRevision = editorRevision
        let uploadOperationId = beginUploadOperation()
        defer { finishUploadOperation(uploadOperationId) }

        do {
            let uploaded = try await imagePipelineManager.processAndUpload(
                imageData: imageData,
                request: ImageUploadRequest(
                    environment: context.session.environment,
                    ownerId: context.session.member.id,
                    namespace: .sharedProfiles,
                    entityId: context.session.member.id,
                    nameHint: context.session.member.displayName
                )
            )
            guard isCurrentUpload(
                uploadOperationId,
                context: context,
                revision: uploadEditorRevision
            ) else { return }
            draft.photoUrl = uploaded.downloadURL
            editorRevision += 1
        } catch is CancellationError {
            return
        } catch {
            guard isCurrentUpload(uploadOperationId, context: context, revision: uploadEditorRevision) else { return }
            reportProfileFailure(
                .uploadFailed(editorRevision: uploadEditorRevision),
                fallbackKey: AccessL10nKey.profileSharedPhotoUploadFailedMessage,
                from: uploadOwnership
            )
        }
    }

    func clearImage() {
        var updatedDraft = draft
        updatedDraft.photoUrl = ""
        updateDraft(updatedDraft)
    }

    func reportImageSelectionFailed() {
        feedbackCenter.show(AccessL10nKey.feedbackUnableSaveChanges)
    }

    func reportCameraPermissionDenied() {
        feedbackCenter.show(AccessL10nKey.feedbackCameraPermissionRequired)
    }

    func reportCameraUnavailable() {
        feedbackCenter.show(AccessL10nKey.feedbackCameraUnavailable)
    }
}

private extension SharedProfileFeatureViewModel {
    private func applyProfiles(_ fetchedProfiles: [SharedProfile], currentMemberId: String, updatesDraft: Bool) {
        profiles = fetchedProfiles.filter(\.hasVisibleContent)
        guard updatesDraft else { return }
        draft = fetchedProfiles.first { $0.userId == currentMemberId }?.toDraft() ?? SharedProfileDraft()
        editorRevision += 1
    }

    private func upsertLocalProfile(_ profile: SharedProfile) {
        profiles.removeAll { $0.userId == profile.userId }
        if profile.hasVisibleContent {
            profiles.append(profile)
        }
        profiles.sort { $0.updatedAtMillis > $1.updatedAtMillis }
        profilesRevision += 1
    }

    private func resetProfileState() {
        leaveProfileRoute()
        profiles = []
        draft = SharedProfileDraft()
        isLoading = false
        hasSuccessfulProfileRead = false
        isSaving = false
        isUploadingImage = false
        isDeleting = false
        editorRevision += 1
        profilesRevision += 1
        activeRefreshOperationId = nil
        activeMutationOperationId = nil
        activeUploadOperationId = nil
    }

    private var authorizedSessionContext: SessionContext? {
        guard let session = authorizedSession,
              session.representsActiveAuthorization,
              storedContextMatches(session) else { return nil }
        return SessionContext(
            session: session,
            identity: sessionIdentity(for: session),
            generation: sessionIdentityEpoch
        )
    }

    private func isCurrentSession(_ context: SessionContext) -> Bool {
        guard let session = authorizedSession, storedContextMatches(session) else { return false }
        return sessionIdentityEpoch == context.generation &&
            sessionIdentity(for: session) == context.identity
    }

    private func isCurrentEditor(_ context: SessionContext, revision: UInt64) -> Bool {
        isCurrentSession(context) && editorRevision == revision
    }

    private func beginRefreshOperation() -> UInt64 {
        if profileFeedbackDialog?.outcome == .loadFailed {
            profileFeedbackDialog = nil
        }
        nextRefreshOperationId += 1
        activeRefreshOperationId = nextRefreshOperationId
        isLoading = true
        return nextRefreshOperationId
    }

    private func isCurrentRefresh(_ operationId: UInt64, context: SessionContext) -> Bool {
        activeRefreshOperationId == operationId && isCurrentSession(context)
    }

    private func finishRefreshOperation(_ operationId: UInt64) {
        guard activeRefreshOperationId == operationId else { return }
        activeRefreshOperationId = nil
        isLoading = false
    }

    private func beginMutationOperation(isDelete: Bool) -> UInt64 {
        nextMutationOperationId += 1
        activeMutationOperationId = nextMutationOperationId
        if isDelete {
            isDeleting = true
        } else {
            isSaving = true
        }
        return nextMutationOperationId
    }

    private func finishMutationOperation(_ operationId: UInt64) {
        guard activeMutationOperationId == operationId else { return }
        activeMutationOperationId = nil
        isSaving = false
        isDeleting = false
    }

    private func beginUploadOperation() -> UInt64 {
        nextUploadOperationId += 1
        activeUploadOperationId = nextUploadOperationId
        isUploadingImage = true
        return nextUploadOperationId
    }

    private func isCurrentUpload(_ operationId: UInt64, context: SessionContext, revision: UInt64) -> Bool {
        activeUploadOperationId == operationId && isCurrentEditor(context, revision: revision)
    }

    private func finishUploadOperation(_ operationId: UInt64) {
        guard activeUploadOperationId == operationId else { return }
        activeUploadOperationId = nil
        isUploadingImage = false
    }

    private struct SessionContext {
        let session: AuthorizedSession
        let identity: SessionIdentity
        let generation: UInt64
    }

    private struct SessionIdentity: Equatable {
        let principalUID: String
        let authenticatedMember: MemberAuthorizationIdentity
        let member: MemberAuthorizationIdentity
        let environment: SessionEnvironment
    }

    private struct MemberAuthorizationIdentity: Equatable {
        let id: String
        let authUID: String?
        let roles: Set<MemberRole>
        let isActive: Bool
        let capabilities: Set<AccessCapability>
    }

    private var authorizedSession: AuthorizedSession? {
        switch sessionViewModel.mode {
        case .authorized(let session):
            session
        case .signedOut, .unauthorized:
            nil
        }
    }

    private func storedContextMatches(_ session: AuthorizedSession) -> Bool {
        guard let currentSession, let currentMember else { return false }
        return sessionIdentity(for: currentSession) == sessionIdentity(for: session) &&
            memberAuthorizationIdentity(for: currentMember) == memberAuthorizationIdentity(for: session.member)
    }

    private func sessionIdentity(for session: AuthorizedSession) -> SessionIdentity {
        SessionIdentity(
            principalUID: session.principal.uid,
            authenticatedMember: memberAuthorizationIdentity(for: session.authenticatedMember),
            member: memberAuthorizationIdentity(for: session.member),
            environment: session.environment
        )
    }

    private func memberAuthorizationIdentity(for member: Member) -> MemberAuthorizationIdentity {
        MemberAuthorizationIdentity(
            id: member.id,
            authUID: member.authUid,
            roles: member.roles,
            isActive: member.isActive,
            capabilities: MemberPermissionMatrix.capabilities(for: member)
        )
    }
}
