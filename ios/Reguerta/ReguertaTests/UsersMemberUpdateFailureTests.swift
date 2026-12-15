import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct UsersMemberUpdateFailureTests {
    @Test(arguments: [false, true])
    func rejectedMemberSaveKeepsDraftAndCanBeRetriedAfterClosingDialog(isUpdating: Bool) async throws {
        let upserter = FailingMemberAdminUpserter(error: URLError(.notConnectedToInternet))
        let scenario = makeUsersEnvironmentScenario(repository: InMemoryMemberRepository(items: []), upserter: upserter)
        let viewModel = scenario.viewModel
        if isUpdating {
            viewModel.startEditing(memberId: scenario.target.id)
        } else {
            viewModel.startCreating()
        }
        var draft = viewModel.draft
        draft.displayName = "Nombre editado"
        if !isUpdating {
            draft.email = "lucia.ui@example.test"
        }
        viewModel.updateDraft(draft)

        #expect(await viewModel.saveDraft() == false)
        let first = try #require(viewModel.pendingMemberSaveFailureID)
        #expect(viewModel.feedbackCenter.messageKey == nil)

        viewModel.dismissMemberSaveFailure(id: first)
        #expect(viewModel.pendingMemberSaveFailureID == nil)
        #expect(viewModel.isEditorOpen)
        #expect(viewModel.draft == draft)
        #expect(viewModel.editingMemberId == (isUpdating ? scenario.target.id : nil))
        #expect(viewModel.membersFeed == [scenario.admin, scenario.target])
        #expect(!viewModel.isSavingMember)

        #expect(await viewModel.saveDraft() == false)
        let second = try #require(viewModel.pendingMemberSaveFailureID)
        viewModel.dismissMemberSaveFailure(id: first)
        #expect(viewModel.pendingMemberSaveFailureID == second)
        viewModel.leaveUsersEditorRoute()
        #expect(viewModel.pendingMemberSaveFailureID == nil)
    }

    @Test func rejectedDeauthorizationLeavesTheAccountActiveAndAllowsAnotherAttempt() async throws {
        let upserter = FailingMemberAdminUpserter(error: URLError(.notConnectedToInternet))
        let scenario = makeUsersEnvironmentScenario(repository: InMemoryMemberRepository(items: []), upserter: upserter)
        let viewModel = scenario.viewModel

        viewModel.requestToggleActive(memberId: scenario.target.id)
        #expect(await viewModel.confirmToggleActive() == false)
        let failureID = try #require(viewModel.pendingMemberSaveFailureID)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.membersFeed.contains(scenario.target))
        #expect(viewModel.highlightedMemberId == nil)

        viewModel.dismissMemberSaveFailure(id: failureID)
        #expect(viewModel.pendingMemberSaveFailureID == nil)
        viewModel.requestToggleActive(memberId: scenario.target.id)
        #expect(viewModel.pendingToggleMember?.isActive == true)
    }

    @Test func delayedAccessFailureCannotOpenADialogAfterLeavingAndReenteringUsers() async throws {
        let upserter = ControlledUsersMemberUpserter()
        defer { upserter.cancelAll() }
        let scenario = makeUsersEnvironmentScenario(repository: InMemoryMemberRepository(items: []), upserter: upserter)
        let viewModel = scenario.viewModel
        _ = try #require(viewModel.beginUsersListVisit())
        viewModel.requestToggleActive(memberId: scenario.target.id)
        let mutation = Task { await viewModel.confirmToggleActive() }
        defer { mutation.cancel() }
        try await upserter.waitUntilWriteCount(1)

        viewModel.leaveUsersListVisit()
        viewModel.leaveUsersEditorRoute()
        _ = try #require(viewModel.beginUsersListVisit())
        upserter.completeWrite(at: 0, failure: URLError(.notConnectedToInternet))

        #expect(await mutation.value == false)
        #expect(viewModel.pendingMemberSaveFailureID == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.membersFeed.contains(scenario.target))
    }
}

struct FailingMemberAdminUpserter: MemberAdminUpserting {
    let error: any Error

    func execute(target _: Member, environment _: SessionEnvironment) async throws -> Member {
        throw error
    }
}
