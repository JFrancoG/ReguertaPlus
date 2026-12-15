import Foundation

struct SharedProfileImageSourceRequest {
    let id = UUID()
    let ownership: SharedProfileRouteOwnership
    var selection: ReguertaImageSource?
}

extension SharedProfileFeatureViewModel {
    var visibleProfileImageSourceDialog: SharedProfileImageSourceRequest? {
        guard let request = currentProfileImageSourceRequest, request.selection == nil else { return nil }
        return request
    }

    var selectedProfileImageSourceRequestID: UUID? {
        guard let request = currentProfileImageSourceRequest, request.selection != nil else { return nil }
        return request.id
    }

    private var canRequestProfileImageSource: Bool {
        !isSaving && !isDeleting && !isUploadingImage && visibleProfileFeedbackDialog == nil
    }

    var currentProfileImageSourceRequest: SharedProfileImageSourceRequest? {
        guard canRequestProfileImageSource, let request = profileImageSourceRequest,
              request.ownership == profileEditorOwnership else { return nil }
        return request
    }

    func requestProfileImageSource(ownership: SharedProfileRouteOwnership) -> Bool {
        guard profileEditorOwnership == ownership, canRequestProfileImageSource,
              currentProfileImageSourceRequest == nil else { return false }
        profileImageSourceRequest = SharedProfileImageSourceRequest(ownership: ownership)
        return true
    }

    func dismissProfileImageSourceDialog(id: UUID) {
        guard visibleProfileImageSourceDialog?.id == id else { return }
        profileImageSourceRequest = nil
    }

    func chooseProfileImageSource(_ source: ReguertaImageSource, id: UUID) {
        guard visibleProfileImageSourceDialog?.id == id else { return }
        profileImageSourceRequest?.selection = source
    }

    func takeProfileImageSourceSelection(id: UUID) -> ReguertaImageSource? {
        guard let request = currentProfileImageSourceRequest, request.id == id,
              let selection = request.selection else { return nil }
        profileImageSourceRequest = nil
        return selection
    }
}
