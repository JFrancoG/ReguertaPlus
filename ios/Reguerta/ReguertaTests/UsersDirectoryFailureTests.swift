import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct UsersDirectoryFailureTests {
    @Test func directoryFailurePreservesAvailableMembersAndDismissesWithoutReadingAgain() async throws {
        let repository = ControlledUsersMemberRepository()
        let scenario = makeUsersEnvironmentScenario(repository: repository, upserter: ImmediateUsersMemberUpserter())
        let viewModel = scenario.viewModel
        let visitID = try #require(viewModel.beginUsersListVisit())
        let refresh = Task { await viewModel.refreshMembers(listVisitID: visitID) }
        defer { refresh.cancel() }
        try await repository.waitUntilReadCount(1)
        repository.failRead(at: 0)
        await refresh.value

        let failureID = try #require(viewModel.pendingUsersLoadFailureID)
        #expect(viewModel.membersFeed == [scenario.admin, scenario.target])
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(!viewModel.isLoadingMembers)

        viewModel.dismissUsersLoadFailure(id: failureID)
        #expect(viewModel.pendingUsersLoadFailureID == nil)
        #expect(viewModel.membersFeed == [scenario.admin, scenario.target])
        #expect(repository.recordedEnvironments() == [.develop])
    }

    @Test(arguments: [false, true])
    func abandonedDirectoryReadIsSilentWhileBackgroundReadKeepsItsFeedback(opensEditor: Bool) async throws {
        let repository = ControlledUsersMemberRepository()
        let scenario = makeUsersEnvironmentScenario(repository: repository, upserter: ImmediateUsersMemberUpserter())
        let viewModel = scenario.viewModel
        let visitID = try #require(viewModel.beginUsersListVisit())
        let refresh = Task { await viewModel.refreshMembers(listVisitID: visitID) }
        defer { refresh.cancel() }
        try await repository.waitUntilReadCount(1)
        if opensEditor {
            viewModel.startCreating()
        } else {
            viewModel.leaveUsersListVisit()
        }
        repository.failRead(at: 0)
        await refresh.value

        #expect(viewModel.pendingUsersLoadFailureID == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(!viewModel.isLoadingMembers)

        let background = Task { await viewModel.refreshMembers() }
        defer { background.cancel() }
        try await repository.waitUntilReadCount(2)
        repository.failRead(at: 1)
        await background.value
        #expect(viewModel.pendingUsersLoadFailureID == nil)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableLoadData)
    }
}
