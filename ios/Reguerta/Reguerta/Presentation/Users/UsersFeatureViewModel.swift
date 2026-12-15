import Foundation
import Observation

@MainActor
@Observable
final class UsersFeatureViewModel {
    @ObservationIgnored let sessionViewModel: SessionViewModel
    @ObservationIgnored let feedbackCenter: GlobalFeedbackCenter
    @ObservationIgnored let memberRepository: any MemberRepository
    @ObservationIgnored let upsertMemberByAdmin: any MemberAdminUpserting
    @ObservationIgnored let memberHighlightClock: PresentationDelayClock
    @ObservationIgnored var memberHighlightTask: Task<Void, Never>?
    @ObservationIgnored var usersListVisitID: UUID?
    @ObservationIgnored private var editorRouteGeneration: UInt64 = 0

    var currentSession: AuthorizedSession?
    var currentMember: Member?
    var membersFeed: [Member] = []
    var draft = MemberDraft()
    var editingMemberId: String?
    var isEditorOpen = false
    var pendingToggleActiveMemberId: String?
    var isLoadingMembers = false
    var pendingUsersLoadFailureID: UInt64?
    private(set) var pendingDuplicateMemberEmailID: UUID?
    private(set) var pendingMemberSaveFailureID: UInt64?
    var isSavingMember = false
    var isTogglingMember = false
    var highlightedMemberId: String?
    var editorRevision: UInt64 = 0
    var sessionIdentityEpoch: UInt64 = 0
    var activeRefreshOperationId: UInt64?
    var nextRefreshOperationId: UInt64 = 0
    var activeMutationOperationId: UInt64?
    var nextMutationOperationId: UInt64 = 0

    var sortedMembers: [Member] {
        membersFeed.sorted { lhs, rhs in
            lhs.displayName.localizedCaseInsensitiveCompare(rhs.displayName) == .orderedAscending
        }
    }

    var editingMember: Member? {
        guard let editingMemberId else { return nil }
        return sortedMembers.first(where: { $0.id == editingMemberId })
    }

    var pendingToggleMember: Member? {
        guard let pendingToggleActiveMemberId else { return nil }
        return sortedMembers.first(where: { $0.id == pendingToggleActiveMemberId })
    }

    var canManageMembers: Bool {
        authorizedSessionContext?.session.member.canManageMembers == true
    }

    var canGrantAdminRole: Bool {
        authorizedSessionContext?.session.member.canGrantAdminRole == true
    }

    var canSubmitEditorDraft: Bool {
        !isSavingMember && (editingMember != nil || draft.hasRequiredFields)
    }

    init(
        sessionViewModel: SessionViewModel,
        feedbackCenter: GlobalFeedbackCenter = GlobalFeedbackCenter(),
        memberRepository: any MemberRepository,
        upsertMemberByAdmin: any MemberAdminUpserting,
        memberHighlightClock: PresentationDelayClock = .continuous
    ) {
        self.sessionViewModel = sessionViewModel
        self.feedbackCenter = feedbackCenter
        self.memberRepository = memberRepository
        self.upsertMemberByAdmin = upsertMemberByAdmin
        self.memberHighlightClock = memberHighlightClock
    }

    func handleSessionModeChange(_ mode: SessionMode) {
        switch mode {
        case .authorized(let session):
            adoptAuthorizedSession(session, sourceMayContainPrivateMembers: true)
            Task { await refreshMembers(recoversInitialFailure: true) }
        case .signedOut, .unauthorized:
            sessionIdentityEpoch += 1
            resetState()
        }
    }

    func refreshMembers(recoversInitialFailure: Bool = false, listVisitID: UUID? = nil) async {
        guard listVisitID == nil || listVisitID == usersListVisitID else { return }
        guard let context = authorizedSessionContext else {
            resetState()
            return
        }
        let session = context.session
        let refreshOperationId = beginRefreshOperation()
        defer { finishRefreshOperation(refreshOperationId) }

        let members: [Member]
        do {
            members = try await performInitialLoadWithRecovery(
                enabled: recoversInitialFailure,
                shouldRetry: { self.isCurrentRefresh(refreshOperationId, context: context) },
                operation: {
                    try await memberRepository.members(
                        visibleTo: session.member,
                        environment: session.environment
                    )
                }
            )
            try Task.checkCancellation()
        } catch is CancellationError {
            return
        } catch {
            guard !Task.isCancelled, isCurrentRefresh(refreshOperationId, context: context) else { return }
            if let listVisitID {
                guard listVisitID == usersListVisitID else { return }
                pendingUsersLoadFailureID = refreshOperationId
            } else {
                feedbackCenter.show(AccessL10nKey.feedbackUnableLoadData)
            }
            return
        }
        guard isCurrentRefresh(refreshOperationId, context: context) else { return }
        let requiresDirectoryRefresh = applyMembers(members, basedOn: session)
        if requiresDirectoryRefresh {
            finishRefreshOperation(refreshOperationId)
            await refreshMembers()
        }
    }

    func startCreating() {
        guard canManageMembers else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminCreate)
            return
        }

        leaveUsersListVisit()
        dismissToggleActive()
        pendingDuplicateMemberEmailID = nil
        pendingMemberSaveFailureID = nil
        draft = MemberDraft()
        editingMemberId = nil
        isEditorOpen = true
        editorRevision += 1
    }

    func startEditing(memberId: String) {
        guard canManageMembers else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminCreate)
            return
        }
        guard let member = sortedMembers.first(where: { $0.id == memberId }) else {
            return
        }

        leaveUsersListVisit()
        dismissToggleActive()
        pendingDuplicateMemberEmailID = nil
        pendingMemberSaveFailureID = nil
        draft = member.toDraft()
        if draft.isCommonPurchaseManager {
            draft.setCommonPurchaseManagerSelection(
                true,
                commonPurchasesCompanyName: l10n(AccessL10nKey.usersEditorCommonPurchaseCompanyName)
            )
        }
        editingMemberId = member.id
        isEditorOpen = true
        editorRevision += 1
    }

    func updateDraft(_ draft: MemberDraft) {
        if self.draft.email != draft.email {
            pendingDuplicateMemberEmailID = nil
        }
        self.draft = draft
        editorRevision += 1
    }

    func setProducer(_ isSelected: Bool) {
        draft.setProducerSelection(isSelected)
        editorRevision += 1
    }

    func setCommonPurchaseManager(_ isSelected: Bool) {
        draft.setCommonPurchaseManagerSelection(
            isSelected,
            commonPurchasesCompanyName: l10n(AccessL10nKey.usersEditorCommonPurchaseCompanyName)
        )
        editorRevision += 1
    }

    func clearEditor() {
        pendingDuplicateMemberEmailID = nil
        pendingMemberSaveFailureID = nil
        draft = MemberDraft()
        editingMemberId = nil
        isEditorOpen = false
        editorRevision += 1
    }

    func leaveUsersEditorRoute() {
        editorRouteGeneration += 1
        pendingDuplicateMemberEmailID = nil
        pendingMemberSaveFailureID = nil
    }

    func dismissDuplicateMemberEmail(id: UUID) {
        guard pendingDuplicateMemberEmailID == id else { return }
        pendingDuplicateMemberEmailID = nil
    }

    func dismissMemberSaveFailure(id: UInt64) {
        guard pendingMemberSaveFailureID == id else { return }
        pendingMemberSaveFailureID = nil
    }

    func submitEditorDraft() {
        let submittedRevision = editorRevision
        let routeGeneration = editorRouteGeneration
        Task {
            guard isEditorOpen, canSubmitEditorDraft,
                  pendingDuplicateMemberEmailID == nil, pendingMemberSaveFailureID == nil,
                  editorRevision == submittedRevision, editorRouteGeneration == routeGeneration else {
                return
            }
            _ = await saveDraft()
        }
    }

    func saveDraft() async -> Bool {
        await saveDraft(editingMemberId: editingMemberId, clearsEditor: true)
    }

    func createAuthorizedMember() async -> Bool {
        editingMemberId = nil
        return await saveDraft(editingMemberId: nil, clearsEditor: false)
    }

    func toggleAdmin(memberId: String) async -> Bool {
        guard let context = authorizedSessionContext else { return false }
        guard activeMutationOperationId == nil, !isSavingMember, !isTogglingMember else { return false }
        guard canGrantAdminRole else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminEditRoles)
            return false
        }
        guard let target = sortedMembers.first(where: { $0.id == memberId }) else {
            return false
        }

        var roles = target.roles
        if roles.contains(.admin) {
            roles.remove(.admin)
        } else {
            roles.insert(.admin)
        }
        if roles.isEmpty {
            roles.insert(.member)
        }

        let updated = target.replacing(roles: roles)
        return await persistMember(target: updated, context: context, kind: .toggle)
    }

    func toggleActive(memberId: String, reportsSaveFailureInDialog: Bool = false) async -> Bool {
        guard let context = authorizedSessionContext else { return false }
        guard activeMutationOperationId == nil, !isSavingMember, !isTogglingMember else { return false }
        guard canManageMembers else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminToggleActive)
            return false
        }
        guard let target = sortedMembers.first(where: { $0.id == memberId }) else {
            return false
        }

        return await persistMember(
            target: target.replacing(isActive: !target.isActive),
            context: context,
            kind: .toggle,
            reportsSaveFailureInDialog: reportsSaveFailureInDialog
        )
    }

    func requestToggleActive(memberId: String) {
        guard pendingMemberSaveFailureID == nil, !isTogglingMember else { return }
        guard canManageMembers else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminToggleActive)
            return
        }
        pendingToggleActiveMemberId = memberId
    }

    func confirmToggleActive() async -> Bool {
        guard let pendingToggleActiveMemberId else { return false }
        self.pendingToggleActiveMemberId = nil
        return await toggleActive(memberId: pendingToggleActiveMemberId, reportsSaveFailureInDialog: true)
    }

    func dismissToggleActive() {
        pendingToggleActiveMemberId = nil
    }

}

private extension UsersFeatureViewModel {
    func saveDraft(editingMemberId: String?, clearsEditor: Bool) async -> Bool {
        guard let context = authorizedSessionContext else { return false }
        guard activeMutationOperationId == nil, !isSavingMember, !isTogglingMember else { return false }
        let showsDuplicateEmailDialog = clearsEditor && isEditorOpen && editingMemberId == nil
        switch draft.validated(
            editingMemberId: editingMemberId,
            members: membersFeed,
            canManageMembers: canManageMembers
        ) {
        case .failure(.memberExists):
            reportDuplicateMemberEmail(showsDialog: showsDuplicateEmailDialog)
            return false
        case .failure(let error):
            feedbackCenter.show(error.feedbackKey)
            return false
        case .success(let validation):
            let saveEditorRevision = editorRevision
            let saveEditingMemberId = self.editingMemberId
            guard let target = buildTargetMember(
                editingMemberId: editingMemberId,
                normalizedEmail: validation.normalizedEmail,
                roles: validation.roles,
                showsDuplicateEmailDialog: showsDuplicateEmailDialog
            ) else {
                return false
            }

            let saved = await persistMember(
                target: target,
                context: context,
                kind: .save,
                reportsSaveFailureInDialog: clearsEditor && isEditorOpen
            )
            if saved,
               editorRevision == saveEditorRevision,
               self.editingMemberId == saveEditingMemberId {
                draft = MemberDraft()
                editorRevision += 1
                if clearsEditor {
                    self.editingMemberId = nil
                    isEditorOpen = false
                }
            }
            return saved
        }
    }

    func reportDuplicateMemberEmail(showsDialog: Bool) {
        if showsDialog {
            if pendingDuplicateMemberEmailID == nil {
                pendingDuplicateMemberEmailID = UUID()
            }
        } else {
            feedbackCenter.show(AccessL10nKey.feedbackMemberExists)
        }
    }

    func buildTargetMember(
        editingMemberId: String?,
        normalizedEmail: String,
        roles: Set<MemberRole>,
        showsDuplicateEmailDialog: Bool
    ) -> Member? {
        if let editingMemberId {
            guard let existing = membersFeed.first(where: { $0.id == editingMemberId }) else {
                return nil
            }
            return existing.replacing(
                displayName: draft.trimmedDisplayName,
                companyName: draft.normalizedCompanyName(roles: roles),
                phoneNumber: draft.normalizedPhoneNumber,
                normalizedEmail: normalizedEmail,
                roles: roles,
                isActive: draft.isActive,
                isCommonPurchaseManager: draft.isCommonPurchaseManager
            )
        }

        let newId = buildMemberId(from: normalizedEmail)
        guard !membersFeed.contains(where: { $0.id == newId }) else {
            reportDuplicateMemberEmail(showsDialog: showsDuplicateEmailDialog)
            return nil
        }

        return Member(
            id: newId,
            displayName: draft.trimmedDisplayName,
            companyName: draft.normalizedCompanyName(roles: roles),
            phoneNumber: draft.normalizedPhoneNumber,
            normalizedEmail: normalizedEmail,
            authUid: nil,
            roles: roles,
            isActive: draft.isActive,
            producerCatalogEnabled: true,
            isCommonPurchaseManager: draft.isCommonPurchaseManager
        )
    }

    func persistMember(
        target: Member,
        context: SessionContext,
        kind: MemberMutationKind,
        reportsSaveFailureInDialog: Bool = false
    ) async -> Bool {
        let session = context.session
        let environment = session.environment
        guard isCurrentSession(context), activeMutationOperationId == nil else { return false }
        do {
            try Task.checkCancellation()
        } catch {
            return false
        }
        let operationId = beginMutation(kind: kind)
        defer { finishMutation(operationId) }

        let submittedRevision = editorRevision
        let submittedRouteGeneration = editorRouteGeneration
        let submittedListVisitID = usersListVisitID
        let updated: Member
        do {
            updated = try await upsertMemberByAdmin.execute(target: target, environment: environment)
        } catch is CancellationError {
            return false
        } catch {
            guard isCurrentMutation(operationId, context: context) else { return false }
            let feedbackKey = memberMutationFailureKey(error)
            if reportsSaveFailureInDialog && feedbackKey == AccessL10nKey.feedbackUnableSaveChanges {
                if editorRevision == submittedRevision,
                   editorRouteGeneration == submittedRouteGeneration,
                   usersListVisitID == submittedListVisitID {
                    pendingMemberSaveFailureID = operationId
                }
            } else {
                feedbackCenter.show(feedbackKey)
            }
            return false
        }
        guard isCurrentMutation(operationId, context: context) else { return false }

        let baseMembers = currentSession?.members ?? session.members
        var locallyUpdatedMembers = baseMembers.map { member in
            member.id == updated.id ? updated : member
        }
        if !locallyUpdatedMembers.contains(where: { $0.id == updated.id }) {
            locallyUpdatedMembers.append(updated)
        }
        sessionViewModel.applyUpdatedAuthorizedMember(updated, members: locallyUpdatedMembers)
        syncFromSessionViewModel()
        highlightMember(updated.id)
        return true
    }

    func syncFromSessionViewModel() {
        guard case .authorized(let session) = sessionViewModel.mode else {
            resetState()
            return
        }
        let requiresDirectoryRefresh = adoptAuthorizedSession(
            session,
            sourceMayContainPrivateMembers: true
        )
        if requiresDirectoryRefresh {
            Task { await refreshMembers() }
        }
    }

    func resetState() {
        leaveUsersListVisit()
        leaveUsersEditorRoute()
        cancelMemberHighlight()
        currentSession = nil
        currentMember = nil
        membersFeed = []
        draft = MemberDraft()
        editingMemberId = nil
        isEditorOpen = false
        pendingToggleActiveMemberId = nil
        isLoadingMembers = false
        isSavingMember = false
        isTogglingMember = false
        editorRevision += 1
        activeRefreshOperationId = nil
        activeMutationOperationId = nil
    }

    func sortedMembers(from members: [Member]) -> [Member] {
        members.sorted {
            $0.displayName.localizedCaseInsensitiveCompare($1.displayName) == .orderedAscending
        }
    }

}
