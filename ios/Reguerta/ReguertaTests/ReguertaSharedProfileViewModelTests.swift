import Foundation
import Testing

@testable import Reguerta

@MainActor
struct ReguertaSharedProfileViewModelTests {
    @Test func sharedProfileViewModelLoadsVisibleProfilesAndOwnDraft() async {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let ownProfile = sharedProfile(
            userId: currentMember.id,
            familyNames: "Familia Uno",
            about: "Perfil propio",
            updatedAtMillis: 10
        )
        let otherProfile = sharedProfile(
            userId: "member_2",
            familyNames: "Familia Dos",
            about: "Otro perfil",
            updatedAtMillis: 20
        )
        let blankProfile = sharedProfile(userId: "blank", updatedAtMillis: 30)
        let viewModel = makeSharedProfileViewModel(
            currentMember: currentMember,
            repository: InMemorySharedProfileRepository(items: [ownProfile, otherProfile, blankProfile])
        )

        await viewModel.refreshProfiles()

        #expect(viewModel.profiles.map(\.userId) == ["member_2", "member_1"])
        #expect(viewModel.draft == ownProfile.toDraft())
    }

    @Test func sharedProfileViewModelResetsStateWhenSessionLeavesAuthorizedMode() {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let viewModel = makeSharedProfileViewModel(currentMember: currentMember)
        viewModel.profiles = [sharedProfile(userId: currentMember.id, familyNames: "Familia")]
        viewModel.draft = SharedProfileDraft(familyNames: "Familia", about: "Texto")
        viewModel.isLoading = true
        viewModel.isSaving = true
        viewModel.isUploadingImage = true
        viewModel.isDeleting = true

        viewModel.handleSessionModeChange(.signedOut)

        #expect(viewModel.currentSession == nil)
        #expect(viewModel.currentMember == nil)
        #expect(viewModel.profiles.isEmpty)
        #expect(viewModel.draft == SharedProfileDraft())
        #expect(viewModel.isLoading == false)
        #expect(viewModel.isSaving == false)
        #expect(viewModel.isUploadingImage == false)
        #expect(viewModel.isDeleting == false)
    }

    @Test func sharedProfileViewModelBlocksSaveWithoutVisibleContent() async {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let repository = InMemorySharedProfileRepository(items: [])
        let viewModel = makeSharedProfileViewModel(currentMember: currentMember, repository: repository)
        viewModel.draft = SharedProfileDraft(familyNames: " ", photoUrl: " ", about: " ")

        let saved = await viewModel.saveProfile()

        #expect(saved == false)
        #expect(await repository.sharedProfile(userId: currentMember.id, environment: .develop) == nil)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackSharedProfileContentRequired)
    }

    @Test func sharedProfileViewModelSavesNormalizedProfileAndRefreshesSnapshot() async {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let repository = InMemorySharedProfileRepository(items: [])
        let viewModel = makeSharedProfileViewModel(
            currentMember: currentMember,
            repository: repository,
            nowMillis: 123
        )
        viewModel.draft = SharedProfileDraft(
            familyNames: "  Familia Uno  ",
            photoUrl: " https://cdn.test/profile.jpg ",
            about: "  Somos una familia  "
        )

        viewModel.profileDestination = .editor
        await viewModel.saveProfileFromEditor(routeRevision: viewModel.profileRouteRevision)

        let profile = await repository.sharedProfile(userId: currentMember.id, environment: .develop)
        #expect(viewModel.profileDestination == .list)
        #expect(viewModel.visibleProfileFeedbackDialog?.outcome == .saved)
        #expect(profile?.familyNames == "Familia Uno")
        #expect(profile?.photoUrl == "https://cdn.test/profile.jpg")
        #expect(profile?.about == "Somos una familia")
        #expect(profile?.updatedAtMillis == 123)
        #expect(viewModel.profiles.map(\.userId) == [currentMember.id])
        #expect(
            viewModel.draft == SharedProfileDraft(
                familyNames: "Familia Uno",
                photoUrl: "https://cdn.test/profile.jpg",
                about: "Somos una familia"
            )
        )
        #expect(viewModel.feedbackCenter.messageKey == nil)
        viewModel.leaveProfileRoute()
        #expect(viewModel.visibleProfileFeedbackDialog == nil)
    }

    @Test func sharedProfileViewModelRetainsDraftWhenRepositoryRejectsSave() async {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let existingProfile = sharedProfile(
            userId: currentMember.id,
            familyNames: "Familia original",
            about: "Perfil original"
        )
        let repository = RejectingSharedProfileRepository(items: [existingProfile])
        let viewModel = makeSharedProfileViewModel(
            currentMember: currentMember,
            repository: repository
        )
        await viewModel.refreshProfiles()
        let rejectedDraft = SharedProfileDraft(
            familyNames: "Familia editada",
            about: "Cambios pendientes"
        )
        viewModel.draft = rejectedDraft

        let saved = await viewModel.saveProfile()

        #expect(saved == false)
        #expect(viewModel.draft == rejectedDraft)
        #expect(viewModel.profiles == [existingProfile])
        #expect(viewModel.isSaving == false)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableSaveChanges)
    }

    @Test func sharedProfileViewModelDeletesOwnProfileAndClearsDraft() async {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let repository = InMemorySharedProfileRepository(
            items: [sharedProfile(userId: currentMember.id, familyNames: "Familia")]
        )
        let viewModel = makeSharedProfileViewModel(currentMember: currentMember, repository: repository)
        await viewModel.refreshProfiles()

        let deleted = await viewModel.deleteProfile()

        #expect(deleted)
        #expect(await repository.sharedProfile(userId: currentMember.id, environment: .develop) == nil)
        #expect(viewModel.profiles.isEmpty)
        #expect(viewModel.draft == SharedProfileDraft())
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackSharedProfileDeleted)
    }

    @Test func sharedProfileViewModelRetainsProfileWhenRepositoryRejectsDelete() async {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let existingProfile = sharedProfile(
            userId: currentMember.id,
            familyNames: "Familia",
            about: "Perfil que debe conservarse"
        )
        let repository = RejectingSharedProfileRepository(items: [existingProfile])
        let viewModel = makeSharedProfileViewModel(
            currentMember: currentMember,
            repository: repository
        )
        await viewModel.refreshProfiles()
        let existingDraft = viewModel.draft

        let deleted = await viewModel.deleteProfile()

        #expect(deleted == false)
        #expect(viewModel.profiles == [existingProfile])
        #expect(viewModel.draft == existingDraft)
        #expect(viewModel.isDeleting == false)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackSharedProfileDeleteFailed)
    }

    @Test func sharedProfileViewModelUploadsImageAndShowsFeedbackOnFailure() async {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let successViewModel = makeSharedProfileViewModel(
            currentMember: currentMember,
            imagePipelineManager: SharedProfileMockImagePipelineManager(
                result: .success("https://cdn.test/upload.jpg")
            )
        )

        await successViewModel.uploadImage(Data([1, 2, 3]))

        #expect(successViewModel.draft.photoUrl == "https://cdn.test/upload.jpg")

        let failureViewModel = makeSharedProfileViewModel(
            currentMember: currentMember,
            imagePipelineManager: SharedProfileMockImagePipelineManager(
                result: .failure(SharedProfileImagePipelineTestError())
            )
        )

        await failureViewModel.uploadImage(Data([1, 2, 3]))

        #expect(failureViewModel.feedbackCenter.messageKey == AccessL10nKey.profileSharedPhotoUploadFailedMessage)
    }

    @Test func sharedProfileViewModelReportsImageSelectionAndCameraFailures() {
        let currentMember = sharedProfileMember(id: "member_1", displayName: "Member One")
        let viewModel = makeSharedProfileViewModel(currentMember: currentMember)

        viewModel.reportImageSelectionFailed()
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableSaveChanges)

        viewModel.reportCameraPermissionDenied()
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackCameraPermissionRequired)

        viewModel.reportCameraUnavailable()
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackCameraUnavailable)
    }

    @Test func previewEnvironmentUsesInMemorySharedProfileDependencies() {
        let environment = ReguertaAppEnvironment.preview()

        #expect(
            environment.accessRootViewModel.sharedProfileViewModel.sessionViewModel === environment.sessionViewModel
        )
        #expect(
            environment.accessRootViewModel.sharedProfileViewModel.sharedProfileRepository
                is InMemorySharedProfileRepository
        )
        #expect(environment.accessRootViewModel.sharedProfileViewModel.imagePipelineManager is NoOpImagePipelineManager)
    }
}

@MainActor
struct SharedProfileDetailActionTests {
    @Test func ownerToolbarIsScopedToTheCurrentDetailAndCancellationIsPassive() async throws {
        let member = sharedProfileMember(id: "owner", displayName: "Owner")
        let own = sharedProfile(userId: member.id, familyNames: "Familia propia")
        let other = sharedProfile(userId: "neighbor", familyNames: "Familia vecina")
        let repository = InMemorySharedProfileRepository(items: [own, other])
        let viewModel = makeSharedProfileViewModel(currentMember: member, repository: repository)
        await viewModel.refreshProfiles()

        #expect(viewModel.profileEditHeaderAction == nil)
        viewModel.profileDestination = .carousel(startingAt: own.userId)
        #expect(viewModel.profileDeleteHeaderAction == nil)
        viewModel.profileDestination = .detail(userID: own.userId, carouselStartID: own.userId)
        let edit = try #require(viewModel.profileEditHeaderAction)
        let delete = try #require(viewModel.profileDeleteHeaderAction)
        delete.action()
        let request = try #require(viewModel.visibleProfileDeletion)
        viewModel.cancelProfileDeletion(id: request.id)
        await viewModel.confirmProfileDeletion(id: request.id)
        #expect(await repository.sharedProfile(userId: own.userId, environment: .develop) == own)
        #expect(viewModel.selectedDetailProfile == own)
        #expect(viewModel.visibleProfileFeedbackDialog == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)

        edit.action()
        #expect(viewModel.profileDestination == .editor)
        #expect(viewModel.profileEditHeaderAction == nil)
        #expect(viewModel.profileDeleteHeaderAction == nil)
        viewModel.profileDestination = .detail(userID: other.userId, carouselStartID: other.userId)
        delete.action()
        edit.action()
        #expect(viewModel.selectedDetailProfile == other)
        #expect(viewModel.visibleProfileDeletion == nil)
        #expect(viewModel.profileEditHeaderAction == nil)
        #expect(viewModel.profileDeleteHeaderAction == nil)
    }

    @Test(arguments: [true, false])
    func confirmedDeletionRunsOnceAndReturnsToTheListOnlyOnSuccess(succeeds: Bool) async throws {
        let member = sharedProfileMember(id: "owner", displayName: "Owner")
        let own = sharedProfile(userId: member.id, familyNames: "Familia propia")
        let other = sharedProfile(userId: "neighbor", familyNames: "Familia vecina")
        let repository = DelayedOwnProfileDeletionRepository(items: [own, other], succeeds: succeeds)
        let viewModel = makeSharedProfileViewModel(currentMember: member, repository: repository)
        await viewModel.refreshProfiles()
        viewModel.profileDestination = .detail(userID: own.userId, carouselStartID: own.userId)
        try #require(viewModel.profileDeleteHeaderAction).action()
        let request = try #require(viewModel.visibleProfileDeletion)

        let deletion = Task { await viewModel.confirmProfileDeletion(id: request.id) }
        defer { repository.operation.cancelAll() }
        try await repository.operation.waitUntilStarted()
        #expect(viewModel.visibleProfileDeletion == nil)
        #expect(viewModel.profileDeleteHeaderAction?.isEnabled == false)
        let duplicate = Task { await viewModel.confirmProfileDeletion(id: request.id) }
        repository.operation.complete()
        await deletion.value
        await duplicate.value

        #expect(await repository.deletedUserIDs == [own.userId])
        #expect(viewModel.profiles.contains(other))
        if succeeds {
            #expect(viewModel.profileDestination == .list)
            #expect(viewModel.profiles.contains(own) == false)
            let confirmation = try #require(viewModel.visibleProfileFeedbackDialog)
            #expect(confirmation.outcome == .deleted)
            #expect(viewModel.feedbackCenter.messageKey == nil)
            viewModel.dismissProfileFeedbackDialog(id: confirmation.id)
            #expect(viewModel.visibleProfileFeedbackDialog == nil)
            #expect(viewModel.profileDestination == .list)
        } else {
            #expect(viewModel.selectedDetailProfile == own)
            let failure = try #require(viewModel.visibleProfileFeedbackDialog)
            #expect(failure.outcome == .deletionFailed)
            #expect(viewModel.feedbackCenter.messageKey == nil)
            viewModel.dismissProfileFeedbackDialog(id: failure.id)
            #expect(viewModel.profileDeleteHeaderAction?.isEnabled == true)
            #expect(viewModel.selectedDetailProfile == own)
            #expect(viewModel.visibleProfileFeedbackDialog == nil)
        }
    }

    @Test(arguments: [true, false], [true, false])
    func aLateDeletionDoesNotOpenTheDialogAfterLeavingTheDetail(signsOut: Bool, succeeds: Bool) async throws {
        let member = sharedProfileMember(id: "owner", displayName: "Owner")
        let own = sharedProfile(userId: member.id, familyNames: "Familia propia")
        let other = sharedProfile(userId: "neighbor", familyNames: "Familia vecina")
        let next = succeeds ? other : own
        let repository = DelayedOwnProfileDeletionRepository(items: [own, other], succeeds: succeeds)
        let viewModel = makeSharedProfileViewModel(currentMember: member, repository: repository)
        await viewModel.refreshProfiles()
        viewModel.profileDestination = .detail(userID: own.userId, carouselStartID: own.userId)
        try #require(viewModel.profileDeleteHeaderAction).action()
        let request = try #require(viewModel.visibleProfileDeletion)

        let deletion = Task { await viewModel.confirmProfileDeletion(id: request.id) }
        defer { repository.operation.cancelAll() }
        try await repository.operation.waitUntilStarted()
        if signsOut {
            viewModel.sessionViewModel.mode = .signedOut
        } else {
            viewModel.leaveProfileRoute()
            viewModel.profileDestination = .detail(userID: next.userId, carouselStartID: next.userId)
        }
        repository.operation.complete()
        await deletion.value

        #expect(viewModel.visibleProfileFeedbackDialog == nil)
        if signsOut {
            #expect(viewModel.feedbackCenter.messageKey == nil)
            #expect(viewModel.profiles.contains(own))
        } else {
            #expect(viewModel.selectedDetailProfile == next)
            #expect(viewModel.profiles.contains(own) == !succeeds)
            let key = succeeds
                ? AccessL10nKey.feedbackSharedProfileDeleted
                : AccessL10nKey.feedbackSharedProfileDeleteFailed
            #expect(viewModel.feedbackCenter.messageKey == key)
        }
    }
}

private actor DelayedOwnProfileDeletionRepository: SharedProfileRepository {
    let operation = SessionRevisionOperation()
    private let items: [SharedProfile]
    private let succeeds: Bool
    private(set) var deletedUserIDs: [String] = []

    init(items: [SharedProfile], succeeds: Bool) {
        self.items = items
        self.succeeds = succeeds
    }

    func allSharedProfiles(environment _: SessionEnvironment) async -> [SharedProfile] { items }

    func sharedProfile(userId: String, environment _: SessionEnvironment) async -> SharedProfile? {
        items.first { $0.userId == userId }
    }

    func upsert(profile: SharedProfile, environment _: SessionEnvironment) async -> SharedProfile { profile }

    func deleteSharedProfile(userId: String, environment _: SessionEnvironment) async throws -> Bool {
        deletedUserIDs.append(userId)
        try await operation.suspend()
        return succeeds
    }
}

@MainActor
func makeSharedProfileViewModel(
    currentMember: Member,
    members: [Member]? = nil,
    repository: (any SharedProfileRepository)? = nil,
    imagePipelineManager: any ImagePipelineManager = SharedProfileMockImagePipelineManager(
        result: .success("https://cdn.test/profile.jpg")
    ),
    nowMillis: Int64 = 100
) -> SharedProfileFeatureViewModel {
    let sessionViewModel = SessionViewModel(dependencies: .preview())
    let resolvedMembers = members ?? [currentMember]
    let session = AuthorizedSession(
        principal: AuthPrincipal(uid: "auth_\(currentMember.id)", email: currentMember.normalizedEmail),
        authenticatedMember: currentMember,
        member: currentMember,
        members: resolvedMembers,
        environment: .develop
    )
    sessionViewModel.mode = .authorized(session)
    let viewModel = SharedProfileFeatureViewModel(
        sessionViewModel: sessionViewModel,
        sharedProfileRepository: repository ?? InMemorySharedProfileRepository(items: []),
        imagePipelineManager: imagePipelineManager,
        nowMillisProvider: { nowMillis }
    )
    viewModel.currentSession = session
    viewModel.currentMember = currentMember
    return viewModel
}

@MainActor
private final class RejectingSharedProfileRepository: SharedProfileRepository {
    private let items: [SharedProfile]

    init(items: [SharedProfile]) {
        self.items = items
    }

    func allSharedProfiles(environment _: SessionEnvironment) async -> [SharedProfile] {
        items.sorted { $0.updatedAtMillis > $1.updatedAtMillis }
    }

    func sharedProfile(userId: String, environment _: SessionEnvironment) async -> SharedProfile? {
        items.first { $0.userId == userId }
    }

    func upsert(profile _: SharedProfile, environment _: SessionEnvironment) async throws -> SharedProfile {
        throw SharedProfileMutationTestError.rejected
    }

    func deleteSharedProfile(userId _: String, environment _: SessionEnvironment) async throws -> Bool {
        throw SharedProfileMutationTestError.rejected
    }
}

private enum SharedProfileMutationTestError: Error {
    case rejected
}

@MainActor func sharedProfileMember(id: String, displayName: String) -> Member {
    Member(
        id: id,
        displayName: displayName,
        normalizedEmail: "\(id)@reguerta.test",
        authUid: "auth_\(id)",
        roles: [.member],
        isActive: true,
        producerCatalogEnabled: true
    )
}

private func sharedProfile(
    userId: String,
    familyNames: String = "",
    photoUrl: String? = nil,
    about: String = "",
    updatedAtMillis: Int64 = 1
) -> SharedProfile {
    SharedProfile(
        userId: userId,
        familyNames: familyNames,
        photoUrl: photoUrl,
        about: about,
        updatedAtMillis: updatedAtMillis
    )
}

private struct SharedProfileImagePipelineTestError: Error {}

private final class SharedProfileMockImagePipelineManager: ImagePipelineManager {
    enum ResultMode {
        case success(String)
        case failure(SharedProfileImagePipelineTestError)
    }

    private let result: ResultMode

    init(result: ResultMode) {
        self.result = result
    }

    func processAndUpload(imageData _: Data, request _: ImageUploadRequest) async throws -> ImageUploadResult {
        switch result {
        case .success(let downloadURL):
            ImageUploadResult(
                downloadURL: downloadURL,
                widthPx: 1,
                heightPx: 1,
                byteSize: 1,
                mimeType: "image/jpeg"
            )
        case .failure(let error):
            throw error
        }
    }
}
