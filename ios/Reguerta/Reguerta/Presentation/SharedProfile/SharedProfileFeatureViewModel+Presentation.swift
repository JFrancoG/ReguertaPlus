import Foundation

enum SharedProfileDestination: Equatable {
    case list
    case carousel(startingAt: String)
    case detail(userID: String, carouselStartID: String)
    case editor
}

struct SharedProfileSessionOwnership: Equatable {
    let memberID: String
    let generation: UInt64
    let revision: UInt64
}

struct SharedProfileRouteOwnership: Equatable {
    let routeRevision: UInt64
    let session: SharedProfileSessionOwnership
}

struct SharedProfileDeletionRequest {
    let id: UUID
    let ownership: SharedProfileRouteOwnership
}

struct SharedProfileFeedbackDialog: Equatable {
    enum Outcome: Equatable {
        case saved
        case deleted
        case loadFailed
        case saveFailed(editorRevision: UInt64)
        case uploadFailed(editorRevision: UInt64)
        case deletionFailed
    }

    let id = UUID()
    let outcome: Outcome
    let ownership: SharedProfileRouteOwnership
}

extension SharedProfileFeatureViewModel {
    var selectedDetailProfile: SharedProfile? {
        guard case let .detail(userID, _) = profileDestination else { return nil }
        return profiles.first { $0.userId == userID }
    }

    var profileTitleOverride: String? {
        if profileDestination == .editor {
            return l10n(AccessL10nKey.profileSharedEditorTitleEdit)
        }
        guard let profile = selectedDetailProfile else { return nil }
        guard profile.familyNames.isEmpty, let currentSession else { return profile.familyNames }
        return displayName(for: profile.userId, in: currentSession)
    }

    private var profileRouteOwnership: SharedProfileRouteOwnership? {
        guard let memberID = authorizedProfileMemberID else { return nil }
        return SharedProfileRouteOwnership(
            routeRevision: profileRouteRevision,
            session: SharedProfileSessionOwnership(
                memberID: memberID,
                generation: sessionIdentityEpoch,
                revision: sessionViewModel.sessionStateRevision
            )
        )
    }

    var ownProfileDetailOwnership: SharedProfileRouteOwnership? {
        guard case let .detail(userID, _) = profileDestination,
              let ownership = profileRouteOwnership, ownership.session.memberID == userID else { return nil }
        return ownership
    }

    var profileListOwnership: SharedProfileRouteOwnership? {
        profileDestination == .list ? profileRouteOwnership : nil
    }

    var profileEditorOwnership: SharedProfileRouteOwnership? {
        profileDestination == .editor ? profileRouteOwnership : nil
    }

    var visibleProfileDeletion: SharedProfileDeletionRequest? {
        guard let request = pendingProfileDeletion, selectedDetailProfile != nil,
              ownProfileDetailOwnership == request.ownership else { return nil }
        return request
    }

    var canChangeOwnProfileFromDetail: Bool {
        selectedDetailProfile != nil && activeMutationOperationId == nil && activeUploadOperationId == nil
            && visibleProfileFeedbackDialog == nil
    }

    var visibleProfileFeedbackDialog: SharedProfileFeedbackDialog? {
        guard let dialog = profileFeedbackDialog, profileRouteOwnership == dialog.ownership else { return nil }
        return isProfileFeedbackDestinationCurrent(for: dialog.outcome) ? dialog : nil
    }

    func leaveProfileRoute() {
        profileFeedbackDialog = nil
        if profileDestination == .list {
            profileRouteRevision &+= 1
        }
        profileDestination = .list
    }

    func dismissProfileFeedbackDialog(id: UUID) {
        guard visibleProfileFeedbackDialog?.id == id else { return }
        profileFeedbackDialog = nil
    }

    func editOwnProfile(ownership: SharedProfileRouteOwnership) {
        guard ownProfileDetailOwnership == ownership, canChangeOwnProfileFromDetail,
              visibleProfileDeletion == nil else { return }
        profileDestination = .editor
    }

    func saveProfileFromEditor(routeRevision: UInt64) async {
        guard profileDestination == .editor, let ownership = profileRouteOwnership,
              ownership.routeRevision == routeRevision, visibleProfileFeedbackDialog == nil,
              currentProfileImageSourceRequest == nil,
              await saveProfile(from: ownership), profileRouteRevision == routeRevision else { return }
        finishProfileChange(.saved)
    }

    func requestProfileDeletion(ownership: SharedProfileRouteOwnership) {
        guard ownProfileDetailOwnership == ownership, canChangeOwnProfileFromDetail,
              visibleProfileDeletion == nil else { return }
        pendingProfileDeletion = SharedProfileDeletionRequest(id: UUID(), ownership: ownership)
    }

    func cancelProfileDeletion(id: UUID) {
        guard pendingProfileDeletion?.id == id else { return }
        pendingProfileDeletion = nil
    }

    func confirmProfileDeletion(id: UUID) async {
        guard let request = visibleProfileDeletion, request.id == id, canChangeOwnProfileFromDetail else { return }
        pendingProfileDeletion = nil
        guard await deleteProfile(from: request.ownership), let ownership = profileRouteOwnership,
              ownership.session == request.ownership.session else { return }
        if ownership == request.ownership {
            finishProfileChange(.deleted)
        } else {
            feedbackCenter.show(AccessL10nKey.feedbackSharedProfileDeleted)
        }
    }

    func reportProfileFailure(
        _ outcome: SharedProfileFeedbackDialog.Outcome,
        fallbackKey: String,
        from ownership: SharedProfileRouteOwnership?
    ) {
        guard !Task.isCancelled else { return }
        if let ownership {
            guard let current = profileRouteOwnership, current.session == ownership.session else { return }
            if current == ownership, isProfileFeedbackDestinationCurrent(for: outcome) {
                profileFeedbackDialog = SharedProfileFeedbackDialog(outcome: outcome, ownership: ownership)
                return
            }
        }
        feedbackCenter.show(fallbackKey)
    }

    private func isProfileFeedbackDestinationCurrent(for outcome: SharedProfileFeedbackDialog.Outcome) -> Bool {
        switch outcome {
        case .saved, .deleted, .loadFailed:
            profileDestination == .list
        case .saveFailed(let revision), .uploadFailed(let revision):
            profileDestination == .editor && editorRevision == revision
        case .deletionFailed:
            selectedDetailProfile != nil
        }
    }

    private func finishProfileChange(_ outcome: SharedProfileFeedbackDialog.Outcome) {
        profileDestination = .list
        guard let ownership = profileRouteOwnership else { return }
        profileFeedbackDialog = SharedProfileFeedbackDialog(outcome: outcome, ownership: ownership)
    }
}
