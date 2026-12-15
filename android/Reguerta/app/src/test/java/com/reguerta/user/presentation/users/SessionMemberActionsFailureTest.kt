package com.reguerta.user.presentation.users

import com.reguerta.user.R
import com.reguerta.user.domain.access.AuthPrincipal
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.MemberAdministrationRepository
import com.reguerta.user.domain.access.MemberManagementException
import com.reguerta.user.domain.access.MemberRepository
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.access.UpsertMemberByAdminUseCase
import com.reguerta.user.domain.access.canManageMembers
import com.reguerta.user.presentation.root.MemberDraft
import com.reguerta.user.presentation.root.SessionMode
import com.reguerta.user.presentation.root.SessionUiState
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionMemberActionsFailureTest {
    @Test
    fun `failed member refresh preserves the authorized directory and reports load feedback`() = runTest {
        val admin = admin()
        val target = member()
        val initial = authorizedState(admin, listOf(admin, target))
        val state = MutableStateFlow(initial)
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            memberRepository = RejectingMemberRepository,
            administrationRepository = ImmediateMemberAdministrationRepository,
            emitMessage = messages::add,
        )

        actions.refreshMembers()
        advanceUntilIdle()

        assertEquals(initial, state.value)
        assertEquals(R.string.feedback_unable_load_data, messages.last())
    }

    @Test
    fun `failed directory entry reports one list failure without global feedback or a retry`() = runTest {
        val admin = admin()
        val initial = authorizedState(admin, listOf(admin, member()))
        val state = MutableStateFlow(initial)
        val messages = mutableListOf<Int>()
        val repository = CountingRejectingMemberRepository()
        var listFailures = 0
        val actions = actions(
            state = state,
            memberRepository = repository,
            administrationRepository = ImmediateMemberAdministrationRepository,
            emitMessage = messages::add,
        )

        actions.refreshMembers(onListFailure = { listFailures += 1 })
        advanceUntilIdle()

        assertEquals(1, listFailures)
        assertEquals(1, repository.readCount)
        assertEquals(initial, state.value)
        assertEquals(emptyList<Int>(), messages)
    }

    @Test
    fun `obsolete directory entry cannot report failure after a newer directory refresh`() = runTest {
        val admin = admin()
        val originalMember = member()
        val refreshedMember = originalMember.copy(displayName = "Updated member")
        val initial = authorizedState(admin, listOf(admin, originalMember))
        val state = MutableStateFlow(initial)
        val firstRead = CompletableDeferred<List<Member>>()
        val repository = object : MemberRepository by RejectingMemberRepository {
            private var readCount = 0

            override suspend fun getMembersVisibleTo(member: Member): List<Member> {
                readCount += 1
                return if (readCount == 1) firstRead.await() else listOf(admin, refreshedMember)
            }
        }
        val messages = mutableListOf<Int>()
        var listFailures = 0
        val actions = actions(
            state = state,
            memberRepository = repository,
            administrationRepository = ImmediateMemberAdministrationRepository,
            emitMessage = messages::add,
        )

        actions.refreshMembers(onListFailure = { listFailures += 1 })
        runCurrent()
        actions.refreshMembers()
        runCurrent()
        firstRead.completeExceptionally(IOException("read rejected"))
        advanceUntilIdle()

        val mode = state.value.mode as SessionMode.Authorized
        assertEquals(listOf(admin, refreshedMember), mode.members)
        assertEquals(0, listFailures)
        assertEquals(emptyList<Int>(), messages)
    }

    @Test
    fun `duplicate creation email keeps the draft and reports one error without a write`() = runTest {
        val actor = admin()
        val listedMember = member()
        val legacyMember = listedMember.copy(
            id = "member_member_1_reguerta_test_017ade53a7",
            normalizedEmail = "",
        )
        val draft = MemberDraft(email = " MEMBER_1@REGUERTA.TEST ", displayName = "New member")
        for (existing in listOf(listedMember, legacyMember)) {
            val initial = authorizedState(actor, listOf(actor, existing)).copy(memberDraft = draft)
            val state = MutableStateFlow(initial)
            val messages = mutableListOf<Int>()
            val writes = mutableListOf<Member>()
            val repository = object : MemberAdministrationRepository {
                override suspend fun upsertMember(member: Member): Member {
                    writes += member
                    return member
                }
            }
            var duplicateEmails = 0
            val actions = actions(
                state = state,
                memberRepository = RejectingMemberRepository,
                administrationRepository = repository,
                emitMessage = messages::add,
            )

            actions.saveMemberDraft(editingMemberId = null, onDuplicateEmail = { duplicateEmails += 1 })
            advanceUntilIdle()

            assertEquals(initial, state.value)
            assertEquals(1, duplicateEmails)
            assertEquals(emptyList<Int>(), messages)
            assertEquals(emptyList<Member>(), writes)
        }
    }

    @Test
    fun `failed member edit preserves the draft and reports a single scoped failure before retry`() = runTest {
        val actor = admin()
        val target = member()
        val draft = MemberDraft(email = target.normalizedEmail, displayName = "Edited name")
        val initial = authorizedState(actor, listOf(actor, target)).copy(memberDraft = draft)
        val state = MutableStateFlow(initial)
        val messages = mutableListOf<Int>()
        val savedMemberIds = mutableListOf<String>()
        val attempts = mutableListOf<Member>()
        val repository = object : MemberAdministrationRepository {
            override suspend fun upsertMember(member: Member): Member {
                attempts += member
                if (attempts.size == 1) throw IOException("write rejected")
                return member
            }
        }
        val actions = actions(
            state = state,
            memberRepository = RejectingMemberRepository,
            administrationRepository = repository,
            emitMessage = messages::add,
        )
        var failures = 0
        val onFailure = { failures += 1 }

        actions.saveMemberDraft(target.id, onSaveFailure = onFailure, onSuccess = savedMemberIds::add)
        advanceUntilIdle()

        val updatedMember = target.copy(displayName = draft.displayName)
        assertEquals(listOf(updatedMember), attempts)
        assertEquals(initial, state.value)
        assertEquals(1, failures)
        assertEquals(emptyList<Int>(), messages)
        assertEquals(emptyList<String>(), savedMemberIds)

        actions.saveMemberDraft(target.id, onSaveFailure = onFailure, onSuccess = savedMemberIds::add)
        advanceUntilIdle()

        val mode = state.value.mode as SessionMode.Authorized
        assertEquals(listOf(updatedMember, updatedMember), attempts)
        assertEquals(updatedMember, mode.members.single { it.id == target.id })
        assertEquals(listOf(target.id), savedMemberIds)
        assertEquals(1, failures)
        assertEquals(emptyList<Int>(), messages)
    }

    @Test
    fun `confirmed member mutation updates local session without directory read back`() = runTest {
        val admin = admin()
        val target = member(isActive = true)
        val repository = CountingRejectingMemberRepository()
        val state = MutableStateFlow(authorizedState(admin, listOf(admin, target)))
        val actions = actions(
            state = state,
            memberRepository = repository,
            administrationRepository = ImmediateMemberAdministrationRepository,
            emitMessage = {},
        )

        val savedMemberIds = mutableListOf<String>()
        actions.toggleActive(target.id, onSuccess = { savedMemberIds += it })
        advanceUntilIdle()

        val mode = state.value.mode as SessionMode.Authorized
        assertEquals(false, mode.members.first { it.id == target.id }.isActive)
        assertEquals(0, repository.readCount)
        assertEquals(listOf(target.id), savedMemberIds)
    }

    @Test
    fun `rejected access change shows only its scoped failure and never reports success`() = runTest {
        val admin = admin()
        val target = member()
        val initial = authorizedState(admin, listOf(admin, target))
        val state = MutableStateFlow(initial)
        val messages = mutableListOf<Int>()
        val savedMemberIds = mutableListOf<String>()
        var failures = 0
        val repository = object : MemberAdministrationRepository {
            override suspend fun upsertMember(member: Member): Member {
                assertEquals(target.copy(isActive = false), member)
                throw IOException("write rejected")
            }
        }
        val actions = actions(
            state = state,
            memberRepository = RejectingMemberRepository,
            administrationRepository = repository,
            emitMessage = messages::add,
        )

        actions.toggleActive(target.id, onSaveFailure = { failures += 1 }, onSuccess = { savedMemberIds += it })
        advanceUntilIdle()

        assertEquals(initial, state.value)
        assertEquals(1, failures)
        assertEquals(emptyList<Int>(), messages)
        assertEquals(emptyList<String>(), savedMemberIds)
    }

    @Test
    fun `last administrator error keeps its specific feedback`() = runTest {
        val admin = admin()
        val initial = authorizedState(admin, listOf(admin))
        val state = MutableStateFlow(initial)
        val messages = mutableListOf<Int>()
        var scopedFailures = 0
        val repository = object : MemberAdministrationRepository {
            override suspend fun upsertMember(member: Member): Member {
                throw MemberManagementException.LastAdminRemoval
            }
        }
        val actions = actions(
            state = state,
            memberRepository = RejectingMemberRepository,
            administrationRepository = repository,
            emitMessage = messages::add,
        )

        actions.toggleActive(admin.id, onSaveFailure = { scopedFailures += 1 })
        advanceUntilIdle()

        assertEquals(initial, state.value)
        assertEquals(0, scopedFailures)
        assertEquals(listOf(R.string.feedback_cannot_remove_last_admin), messages)
    }

    @Test
    fun `self deactivation immediately removes private member data`() = runTest {
        val admin = admin()
        val otherAdmin = admin(id = "other_admin")
        val target = member()
        val state = MutableStateFlow(authorizedState(admin, listOf(admin, otherAdmin, target)))
        val actions = actions(
            state = state,
            memberRepository = RejectingMemberRepository,
            administrationRepository = ImmediateMemberAdministrationRepository,
            emitMessage = {},
        )

        actions.toggleActive(admin.id)
        advanceUntilIdle()

        val mode = state.value.mode as SessionMode.Authorized
        assertEquals(false, mode.member.isActive)
        assertEquals(false, mode.member.canManageMembers)
        assertEquals(
            false,
            mode.members.any { it.id == target.id && (it.normalizedEmail.isNotEmpty() || it.authUid != null) },
        )
    }

    @Test
    fun `stale member mutation from a previous session publishes nothing`() = runTest {
        val oldAdmin = admin()
        val target = member()
        val administrationRepository = SuspendedMemberAdministrationRepository()
        val initial = authorizedState(oldAdmin, listOf(oldAdmin, target))
        val state = MutableStateFlow(initial)
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            memberRepository = RejectingMemberRepository,
            administrationRepository = administrationRepository,
            emitMessage = messages::add,
        )

        val savedMemberIds = mutableListOf<String>()
        var scopedFailures = 0
        actions.toggleActive(target.id, onSaveFailure = { scopedFailures += 1 }, onSuccess = { savedMemberIds += it })
        runCurrent()
        administrationRepository.writeStarted.await()
        val replacementAdmin = admin(id = "new_admin")
        val replacement = authorizedState(replacementAdmin, listOf(replacementAdmin))
            .copy(sessionEpoch = initial.sessionEpoch + 1)
        state.value = replacement
        administrationRepository.completeWrite()
        advanceUntilIdle()

        assertEquals(replacement, state.value)
        assertEquals(emptyList<Int>(), messages)
        assertEquals(emptyList<String>(), savedMemberIds)
        assertEquals(0, scopedFailures)
    }

    private suspend fun actions(
        state: MutableStateFlow<SessionUiState>,
        memberRepository: MemberRepository,
        administrationRepository: MemberAdministrationRepository,
        emitMessage: (Int) -> Unit,
    ) = SessionMemberActions(
        uiState = state,
        scope = kotlinx.coroutines.CoroutineScope(currentCoroutineContext()),
        memberRepository = memberRepository,
        upsertMemberByAdmin = UpsertMemberByAdminUseCase(administrationRepository),
        emitMessage = emitMessage,
    )
}

private object RejectingMemberRepository : MemberRepository {
    override suspend fun findByAuthUid(authUid: String): Member? = null
    override suspend fun getMembersVisibleTo(member: Member): List<Member> = throw IOException("read rejected")
    override suspend fun updateOwnProducerCatalogEnabled(member: Member, isEnabled: Boolean): Member = member
}

private class CountingRejectingMemberRepository : MemberRepository {
    var readCount = 0
        private set

    override suspend fun findByAuthUid(authUid: String): Member? = null

    override suspend fun getMembersVisibleTo(member: Member): List<Member> {
        readCount += 1
        throw IOException("read rejected")
    }

    override suspend fun updateOwnProducerCatalogEnabled(member: Member, isEnabled: Boolean): Member = member
}

private object ImmediateMemberAdministrationRepository : MemberAdministrationRepository {
    override suspend fun upsertMember(member: Member): Member = member
}

private class SuspendedMemberAdministrationRepository : MemberAdministrationRepository {
    val writeStarted = CompletableDeferred<Unit>()
    private val writeResult = CompletableDeferred<Member>()
    private var submitted: Member? = null

    override suspend fun upsertMember(member: Member): Member {
        submitted = member
        writeStarted.complete(Unit)
        return writeResult.await()
    }

    fun completeWrite() {
        writeResult.complete(checkNotNull(submitted))
    }
}

private fun authorizedState(actor: Member, members: List<Member>) = SessionUiState(
    sessionEpoch = 1L,
    mode = SessionMode.Authorized(
        principal = AuthPrincipal(uid = checkNotNull(actor.authUid), email = actor.normalizedEmail),
        authenticatedMember = actor,
        member = actor,
        members = members,
    ),
)

private fun admin(id: String = "admin") = Member(
    id = id,
    displayName = "Admin",
    normalizedEmail = "$id@reguerta.test",
    authUid = "auth_$id",
    roles = setOf(MemberRole.MEMBER, MemberRole.ADMIN),
    isActive = true,
    producerCatalogEnabled = true,
)

private fun member(id: String = "member_1", isActive: Boolean = true) = Member(
    id = id,
    displayName = "Member",
    normalizedEmail = "$id@reguerta.test",
    authUid = null,
    roles = setOf(MemberRole.MEMBER),
    isActive = isActive,
    producerCatalogEnabled = true,
)
