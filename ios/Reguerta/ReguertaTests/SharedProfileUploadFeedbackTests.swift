import Foundation
import Testing

@testable import Reguerta

@MainActor
struct SharedProfileUploadFeedbackTests {
    @Test(arguments: [false, true])
    func failedUploadKeepsDraftAndRespectsEditorVisit(reopensEditor: Bool) async throws {
        let member = sharedProfileMember(id: "member_1", displayName: "Member One")
        let pipeline = EnvironmentSuspendedImagePipelineManager()
        let viewModel = makeSharedProfileViewModel(currentMember: member, imagePipelineManager: pipeline)
        let draft = SharedProfileDraft(familyNames: "Familia", photoUrl: "https://cdn.test/current.jpg", about: "Bio")
        viewModel.updateDraft(draft)
        viewModel.profileDestination = .editor
        let uploadOwnership = try #require(viewModel.profileEditorOwnership)

        let upload = Task { await viewModel.uploadImage(Data([1]), from: uploadOwnership) }
        defer { upload.cancel() }
        try await pipeline.waitUntilUploadStarts(environment: .develop)
        if reopensEditor {
            viewModel.leaveProfileRoute()
            viewModel.profileDestination = .editor
        }
        pipeline.rejectUpload(environment: .develop)
        await upload.value

        #expect(viewModel.profileDestination == .editor)
        #expect(viewModel.draft == draft)
        #expect(!viewModel.isUploadingImage)
        if reopensEditor {
            #expect(viewModel.visibleProfileFeedbackDialog == nil)
            #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.profileSharedPhotoUploadFailedMessage)
        } else {
            let dialog = try #require(viewModel.visibleProfileFeedbackDialog)
            #expect(dialog.outcome == .uploadFailed(editorRevision: viewModel.editorRevision))
            #expect(viewModel.feedbackCenter.messageKey == nil)
            viewModel.dismissProfileFeedbackDialog(id: dialog.id)
            #expect(viewModel.visibleProfileFeedbackDialog == nil)
            #expect(viewModel.draft == draft)
            #expect(viewModel.requestProfileImageSource(ownership: uploadOwnership))
        }
    }
}
