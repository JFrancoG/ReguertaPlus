import Foundation
import Testing

@testable import Reguerta

@MainActor
struct ShiftNotificationDetailPresentationTests {
    @Test func currentGenericNotificationPublishesFreshAuthorizedDetail() async {
        let fixture = makeFixture(repository: ImmediateShiftNotificationDetailRepository(detail: detail))

        await fixture.viewModel.openNotificationDetail(eventID: "event_1")

        #expect(fixture.viewModel.notificationShiftDetail == detail)
        #expect(fixture.viewModel.loadingNotificationDetailEventID == nil)
    }

    @Test func lateDetailCannotCrossSessionReplacement() async throws {
        let repository = SuspendedShiftNotificationDetailRepository(detail: detail)
        let fixture = makeFixture(repository: repository)
        let opening = Task { await fixture.viewModel.openNotificationDetail(eventID: "event_1") }
        try await repository.waitUntilRequestStarts()

        fixture.sessionViewModel.mode = .signedOut
        fixture.viewModel.handleSessionModeChange(.signedOut)
        repository.completeRequest()
        await opening.value

        #expect(fixture.viewModel.notificationShiftDetail == nil)
        #expect(fixture.viewModel.loadingNotificationDetailEventID == nil)
    }

    @Test func foldingNotificationIgnoresAnInFlightDetailResponse() async throws {
        let repository = SuspendedShiftNotificationDetailRepository(detail: detail)
        let fixture = makeFixture(repository: repository)
        let model = fixture.viewModel
        let opening = Task { await model.toggleNotificationDetail(eventID: "event_1") }
        try await repository.waitUntilRequestStarts()
        #expect(model.loadingNotificationDetailEventID == "event_1")

        await model.toggleNotificationDetail(eventID: "event_1")
        #expect(model.loadingNotificationDetailEventID == nil)
        repository.completeRequest()
        await opening.value

        #expect(model.notificationShiftDetail == nil)
        #expect(model.loadingNotificationDetailEventID == nil)
    }

    @Test func reopeningNotificationReadsTheCurrentDetailAgain() async {
        let repository = ImmediateShiftNotificationDetailRepository(detail: detail)
        let model = makeFixture(repository: repository).viewModel

        await model.toggleNotificationDetail(eventID: "event_1")
        #expect(model.notificationShiftDetail == detail)
        await model.toggleNotificationDetail(eventID: "event_1")
        #expect(model.notificationShiftDetail == nil)
        #expect(repository.requestedEventIds == ["event_1"])

        let updatedDetail = ShiftNotificationDetail(
            eventID: "event_1",
            assignmentRevision: 4,
            documentRevision: 6,
            shift: detail.shift
        )
        repository.detail = updatedDetail
        await model.toggleNotificationDetail(eventID: "event_1")
        #expect(model.notificationShiftDetail == updatedDetail)
        #expect(repository.requestedEventIds == ["event_1", "event_1"])
    }

    @Test func routeExitClearsEphemeralDetail() async {
        let model = makeFixture(repository: ImmediateShiftNotificationDetailRepository(detail: detail)).viewModel
        await model.openNotificationDetail(eventID: "event_1")

        model.leaveNotificationsRoute()

        #expect(model.notificationShiftDetail == nil)
    }

    @Test func acknowledgingProtectedDetailFailureLeavesNoticeFoldedWithoutReadingAgain() async throws {
        let repository = FailingShiftNotificationDetailRepository()
        let model = makeFixture(repository: repository).viewModel

        await model.toggleNotificationDetail(eventID: "event_1")
        let dialogID = try #require(model.visibleNotificationDetailFailureID)
        #expect(model.notificationShiftDetail == nil)
        #expect(model.loadingNotificationDetailEventID == nil)
        #expect(model.feedbackCenter.messageKey == nil)

        model.dismissNotificationDetailFailure(id: dialogID)
        #expect(model.visibleNotificationDetailFailureID == nil)
        #expect(repository.requestedEventIds == ["event_1"])

        await model.toggleNotificationDetail(eventID: "event_1")
        let retryDialogID = try #require(model.visibleNotificationDetailFailureID)
        model.dismissNotificationDetailFailure(id: dialogID)
        #expect(model.visibleNotificationDetailFailureID == retryDialogID)
        #expect(repository.requestedEventIds == ["event_1", "event_1"])
    }

    @Test(arguments: InterruptedDetailRead.allCases)
    func anInterruptedReadCannotPresentAFailure(interruption: InterruptedDetailRead) async throws {
        let repository = FailingShiftNotificationDetailRepository(suspends: true)
        let fixture = makeFixture(repository: repository)
        let model = fixture.viewModel
        let opening = Task { await model.toggleNotificationDetail(eventID: "event_1") }
        try await repository.waitUntilRequestStarts()

        switch interruption {
        case .fold:
            await model.toggleNotificationDetail(eventID: "event_1")
        case .leaveRoute:
            model.leaveNotificationsRoute()
        case .replaceSession:
            fixture.sessionViewModel.mode = .signedOut
            model.handleSessionModeChange(.signedOut)
        }
        repository.completeRequest()
        await opening.value

        #expect(model.visibleNotificationDetailFailureID == nil)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(model.loadingNotificationDetailEventID == nil)
        #expect(repository.requestedEventIds == ["event_1"])
    }

    @Test func authorizedDeepLinkFailureWaitsUntilPermissionDialogIsClosed() async {
        let repository = FailingShiftNotificationDetailRepository()
        let model = makeFixture(
            repository: repository,
            notificationRepository: InMemoryNotificationRepository(items: [genericShiftNotification]),
            pushPermissionIsActive: false
        ).viewModel
        model.notificationsFeed = []

        let visitID = model.beginNotificationsInboxVisit()
        await model.prepareNotificationsRoute(inboxVisitID: visitID, openingEventID: "event_1")

        #expect(model.showsPushNotificationPermissionDialog)
        #expect(model.visibleNotificationDetailFailureID == nil)
        #expect(repository.requestedEventIds == ["event_1"])
        model.dismissPushNotificationPermissionDialog()
        #expect(model.visibleNotificationDetailFailureID != nil)
        #expect(model.feedbackCenter.messageKey == nil)
    }

    enum InterruptedDetailRead: CaseIterable {
        case fold
        case leaveRoute
        case replaceSession
    }

    @Test func failedInboxRefreshPurgesRichDetailButPreservesGenericRow() async {
        let fixture = makeFixture(
            repository: ImmediateShiftNotificationDetailRepository(detail: detail),
            notificationRepository: OfflineNotificationRepository()
        )
        await fixture.viewModel.openNotificationDetail(eventID: "event_1")
        #expect(fixture.viewModel.notificationShiftDetail == detail)

        await fixture.viewModel.refreshNotifications()

        #expect(fixture.viewModel.notificationsFeed == [genericShiftNotification])
        #expect(fixture.viewModel.notificationShiftDetail == nil)
        #expect(fixture.viewModel.loadingNotificationDetailEventID == nil)
    }

    @Test func openedPushRefreshesInboxBeforeFetchingAuthorizedDetail() async {
        let notificationRepository = InMemoryNotificationRepository(items: [genericShiftNotification])
        let fixture = makeFixture(
            repository: ImmediateShiftNotificationDetailRepository(detail: detail),
            notificationRepository: notificationRepository
        )
        fixture.viewModel.notificationsFeed = []

        let visitID = fixture.viewModel.beginNotificationsInboxVisit()
        await fixture.viewModel.prepareNotificationsRoute(inboxVisitID: visitID, openingEventID: "event_1")

        #expect(fixture.viewModel.notificationShiftDetail == detail)
        #expect(fixture.viewModel.notificationsFeed.map(\.id) == ["event_1"])
    }

    @Test func retryCanOpenThePushNoticeMissingFromTheFailedInboxRead() async {
        let notificationRepository = ReviewControlledNotificationRepository()
        let detailRepository = ImmediateShiftNotificationDetailRepository(detail: detail)
        let model = makeFixture(repository: detailRepository, notificationRepository: notificationRepository).viewModel
        model.notificationsFeed = []
        let visitID = model.beginNotificationsInboxVisit()
        let opening = Task { await model.prepareNotificationsRoute(inboxVisitID: visitID, openingEventID: "event_1") }
        await notificationRepository.waitForNotificationCount(1)
        await notificationRepository.waitForReadIDCount(1)
        await notificationRepository.completeReadIDs(0, with: .success([]))
        let failure = RepositoryError.unavailable(resource: "notificationEvents")
        await notificationRepository.completeNotification(0, with: .failure(failure))
        await opening.value
        guard case let .failed(failedOperationID) = model.notificationsInboxState else {
            Issue.record("Expected an inbox load error before opening the push detail.")
            return
        }
        #expect(detailRepository.requestedEventIds.isEmpty)

        let retry = Task { await model.retryNotificationsInboxLoad(failedOperationID: failedOperationID) }
        await notificationRepository.waitForNotificationCount(2)
        await notificationRepository.waitForReadIDCount(2)
        await notificationRepository.completeReadIDs(1, with: .success([]))
        await notificationRepository.completeNotification(1, with: .success([genericShiftNotification]))
        await retry.value

        #expect(model.notificationsInboxState == .loaded)
        #expect(detailRepository.requestedEventIds == ["event_1"])
        #expect(model.notificationShiftDetail == detail)
    }

    private var detail: ShiftNotificationDetail {
        ShiftNotificationDetail(
            eventID: "event_1",
            assignmentRevision: 4,
            documentRevision: 5,
            shift: ShiftAssignment(
                id: "delivery_1",
                type: .delivery,
                dateMillis: 1_788_127_200_000,
                assignedUserIds: ["member_1"],
                helperUserId: "member_2",
                status: .planned,
                source: "app",
                createdAtMillis: 1,
                updatedAtMillis: 2
            )
        )
    }

    private func makeFixture(
        repository: any ShiftNotificationDetailRepository,
        notificationRepository: any NotificationRepository = InMemoryNotificationRepository(),
        pushPermissionIsActive: Bool = true
    ) -> (viewModel: NewsNotificationsFeatureViewModel, sessionViewModel: SessionViewModel) {
        let member = Member(
            id: "member_1",
            displayName: "Member One",
            normalizedEmail: "member1@reguerta.test",
            authUid: "auth_member_1",
            roles: [.member],
            isActive: true,
            producerCatalogEnabled: true
        )
        let helper = Member(
            id: "member_2",
            displayName: "Member Two",
            normalizedEmail: "member2@reguerta.test",
            authUid: "auth_member_2",
            roles: [.member],
            isActive: true,
            producerCatalogEnabled: true
        )
        let session = AuthorizedSession(
            principal: AuthPrincipal(uid: "auth_member_1", email: member.normalizedEmail),
            authenticatedMember: member,
            member: member,
            members: [member, helper],
            environment: .develop
        )
        let sessionViewModel = SessionViewModel(dependencies: .preview())
        sessionViewModel.mode = .authorized(session)
        let permissionProvider = FixedPushNotificationPermissionProvider(isActive: pushPermissionIsActive)
        let viewModel = NewsNotificationsFeatureViewModel(
            sessionViewModel: sessionViewModel,
            newsRepository: InMemoryNewsRepository(),
            notificationRepository: notificationRepository,
            shiftNotificationDetailRepository: repository,
            pushNotificationPermissionProvider: permissionProvider,
            imagePipelineManager: NoOpImagePipelineManager(),
            nowMillisProvider: { 0 }
        )
        viewModel.currentSession = session
        viewModel.currentMember = member
        viewModel.currentEnvironment = .develop
        viewModel.notificationsFeed = [genericShiftNotification]
        return (viewModel, sessionViewModel)
    }

    private var genericShiftNotification: NotificationEvent {
        NotificationEvent(
            id: "event_1",
            title: "Turnos actualizados",
            body: "Consulta la aplicación para ver la información actualizada.",
            type: "shift_updated",
            target: "users",
            userIds: ["member_1"],
            segmentType: nil,
            targetRole: nil,
            createdBy: "system",
            sentAtMillis: 1,
            weekKey: nil,
            contentPolicy: .authorizedFetchRequired
        )
    }
}

@MainActor
private final class ImmediateShiftNotificationDetailRepository: ShiftNotificationDetailRepository {
    var detail: ShiftNotificationDetail
    private(set) var requestedEventIds: [String] = []

    init(detail: ShiftNotificationDetail) {
        self.detail = detail
    }

    func currentDetail(
        eventID: String,
        memberID _: String,
        environment _: SessionEnvironment
    ) async -> ShiftNotificationDetail {
        requestedEventIds.append(eventID)
        return detail
    }
}

@MainActor
private final class SuspendedShiftNotificationDetailRepository: ShiftNotificationDetailRepository {
    private let operation = SessionRevisionOperation()
    private let detail: ShiftNotificationDetail

    init(detail: ShiftNotificationDetail) {
        self.detail = detail
    }

    func currentDetail(
        eventID _: String,
        memberID _: String,
        environment _: SessionEnvironment
    ) async throws -> ShiftNotificationDetail {
        try await operation.suspend()
        return detail
    }

    func waitUntilRequestStarts() async throws { try await operation.waitUntilStarted() }
    func completeRequest() { operation.complete() }
}

@MainActor
private final class FailingShiftNotificationDetailRepository: ShiftNotificationDetailRepository {
    private let operation = SessionRevisionOperation()
    private let suspends: Bool
    private(set) var requestedEventIds: [String] = []

    init(suspends: Bool = false) {
        self.suspends = suspends
    }

    func currentDetail(
        eventID: String,
        memberID _: String,
        environment _: SessionEnvironment
    ) async throws -> ShiftNotificationDetail {
        requestedEventIds.append(eventID)
        if suspends {
            try await operation.suspend()
        }
        throw RepositoryError.unavailable(resource: "notifications.shiftDetail")
    }

    func waitUntilRequestStarts() async throws { try await operation.waitUntilStarted() }
    func completeRequest() { operation.complete() }
}

private actor OfflineNotificationRepository: NotificationRepository {
    private enum Failure: Error {
        case unavailable
    }

    func notifications(visibleTo _: Member, environment _: SessionEnvironment) async throws -> [NotificationEvent] {
        throw Failure.unavailable
    }

    func allNotifications(environment _: SessionEnvironment) async throws -> [NotificationEvent] {
        throw Failure.unavailable
    }

    func readNotificationIds(memberId _: String, environment _: SessionEnvironment) async throws -> Set<String> {
        throw Failure.unavailable
    }

    func markNotificationsRead(
        memberId _: String,
        notificationIds _: [String],
        readAtMillis _: Int64,
        environment _: SessionEnvironment
    ) async throws {
        throw Failure.unavailable
    }

    func send(event _: NotificationEvent, environment _: SessionEnvironment) async throws -> NotificationEvent {
        throw Failure.unavailable
    }
}
