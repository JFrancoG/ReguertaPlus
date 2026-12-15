import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ProductPhotoUploadFailureTests {
    @Test func failedUploadKeepsThePreviousPhotoAndAllowsRetryAfterDismissal() async throws {
        let currentProducer = producer(id: "producer_photo", parity: .even)
        let pipeline = EnvironmentSuspendedImagePipelineManager()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            imagePipelineManager: pipeline
        )
        viewModel.startCreating()
        let draft = ProductDraft(name: "Calabacines", description: "De la huerta", productImageUrl: "previous.jpg")
        viewModel.draft = draft
        let upload = Task { await viewModel.uploadImage(Data([1])) }
        defer { upload.cancel() }
        try await pipeline.waitUntilUploadStarts(environment: .develop)

        pipeline.rejectUpload(environment: .develop)
        await upload.value

        #expect(viewModel.draft == draft)
        #expect(!viewModel.isUploadingImage)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        let failureID = try #require(viewModel.productPhotoUploadFailureID)
        viewModel.dismissProductPhotoUploadFailure(id: failureID + 1)
        #expect(viewModel.productPhotoUploadFailureID == failureID)
        viewModel.dismissProductPhotoUploadFailure(id: failureID)
        #expect(viewModel.productPhotoUploadFailureID == nil)
        #expect(viewModel.draft == draft)

        let retry = Task { await viewModel.uploadImage(Data([2])) }
        defer { retry.cancel() }
        try await pipeline.waitUntilUploadStarts(environment: .develop)
        pipeline.completeUpload(environment: .develop, downloadURL: "replacement.jpg")
        await retry.value

        var updatedDraft = draft
        updatedDraft.productImageUrl = "replacement.jpg"
        #expect(viewModel.draft == updatedDraft)
        #expect(viewModel.productPhotoUploadFailureID == nil)
        #expect(!viewModel.isUploadingImage)
    }

    @Test func rejectedUploadDoesNotPresentFeedbackAfterLeavingTheCatalog() async throws {
        let currentProducer = producer(id: "producer_abandoned_photo", parity: .even)
        let pipeline = EnvironmentSuspendedImagePipelineManager()
        let viewModel = await makeProductsViewModel(
            currentMember: currentProducer,
            members: [currentProducer],
            imagePipelineManager: pipeline
        )
        viewModel.startCreating()
        let draft = ProductDraft(name: "Calabacines", productImageUrl: "previous.jpg")
        viewModel.draft = draft
        let upload = Task { await viewModel.uploadImage(Data([1])) }
        defer { upload.cancel() }
        try await pipeline.waitUntilUploadStarts(environment: .develop)

        viewModel.leaveProductCatalogVisit()
        pipeline.rejectUpload(environment: .develop)
        await upload.value

        #expect(viewModel.productPhotoUploadFailureID == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.draft == draft)
        #expect(!viewModel.isUploadingImage)
    }
}
