package com.reguerta.user.presentation.shifts

import com.reguerta.user.R
import com.reguerta.user.domain.RepositoryErrorKind
import com.reguerta.user.domain.RepositoryException
import com.reguerta.user.domain.access.AuthPrincipal
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryCalendarRepository
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftPlanningRequest
import com.reguerta.user.domain.shifts.ShiftPlanningCandidate
import com.reguerta.user.domain.shifts.ShiftPlanningCandidateReference
import com.reguerta.user.domain.shifts.ShiftPlanningCompletedSummary
import com.reguerta.user.domain.shifts.ShiftPlanningInspectionRepository
import com.reguerta.user.domain.shifts.ShiftPlanningMode
import com.reguerta.user.domain.shifts.ShiftPlanningPreviewReference
import com.reguerta.user.domain.shifts.ShiftPlanningRequestObservation
import com.reguerta.user.domain.shifts.ShiftPlanningRequestIntent
import com.reguerta.user.domain.shifts.ShiftPlanningRequestStatus
import com.reguerta.user.domain.shifts.ShiftPlanningRequestRepository
import com.reguerta.user.domain.shifts.ShiftPlanningSubplanSummary
import com.reguerta.user.domain.shifts.ShiftRepository
import com.reguerta.user.domain.shifts.ShiftStatus
import com.reguerta.user.domain.shifts.ShiftSwapApplyRejected
import com.reguerta.user.domain.shifts.ShiftSwapApplyRejection
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapCancellationRejected
import com.reguerta.user.domain.shifts.ShiftSwapCancellationRejection
import com.reguerta.user.domain.shifts.ShiftSwapCreateRejected
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapRequestRepository
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapResponse
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejected
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejection
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.domain.shifts.ShiftType
import com.reguerta.user.presentation.auth.clearCommunitySessionStateIfInvalidated
import com.reguerta.user.presentation.auth.toSignedOutSessionState
import com.reguerta.user.presentation.auth.reconcileAuthorizedShiftState
import com.reguerta.user.presentation.auth.resolveAuthorizedSessionAccessTransition
import com.reguerta.user.presentation.root.AcknowledgedShiftSwapReadback
import com.reguerta.user.presentation.root.SessionFormActions
import com.reguerta.user.presentation.root.SessionMode
import com.reguerta.user.presentation.root.SessionUiState
import com.reguerta.user.presentation.root.ShiftSwapApplication
import com.reguerta.user.presentation.root.ShiftSwapCreateRejection
import com.reguerta.user.presentation.root.ShiftSwapAvailabilityCheck
import com.reguerta.user.presentation.root.ShiftSwapDraft
import com.reguerta.user.presentation.root.ShiftSwapResponseInFlight
import com.reguerta.user.presentation.root.ShiftSwapTarget
import com.reguerta.user.presentation.root.ShiftSwapSubmission
import com.reguerta.user.presentation.root.ShiftSwapSubmissionStatus
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionShiftActionsFailureTest {
    @Test
    fun `completed activation updates board and upcoming shifts once without restart`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val previous = shift("previous")
        val activatedDelivery = shift("activated-delivery", dateMillis = 2_000L)
        val activatedMarket = shift("activated-market", dateMillis = 3_000L, type = ShiftType.MARKET)
        val shiftRepository = CountingShiftRepository(
            ArrayDeque(
                listOf(
                    listOf(previous),
                    listOf(activatedDelivery, activatedMarket),
                ),
            ),
        )
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            shiftRepository = shiftRepository,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        actions.refreshShifts()
        runCurrent()
        assertEquals(listOf(previous), state.value.shiftsFeed)
        assertEquals(previous, state.value.nextDeliveryShift)
        assertEquals(null, state.value.updatedShiftBoardActivationRequestId)

        inspection.emit(completedActivationObservation())
        runCurrent()
        assertEquals(listOf(activatedDelivery, activatedMarket), state.value.shiftsFeed)
        assertEquals(activatedDelivery, state.value.nextDeliveryShift)
        assertEquals(activatedMarket, state.value.nextMarketShift)
        inspection.emit(completedActivationObservation())
        runCurrent()

        assertEquals(2, shiftRepository.readCount)
        assertEquals(completedActivationObservation(), state.value.shiftPlanningObservation)
        assertFalse(state.value.isRefreshingShiftsAfterActivation)
        assertEquals(completedActivationObservation().id, state.value.updatedShiftBoardActivationRequestId)
    }

    @Test
    fun `activation board confirmation requires a successful read including retry`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val refreshedBoard = listOf(shift("published"))
        val repository = QueuedShiftRepository(
            ArrayDeque(listOf(Result.failure(IOException("read failed")), Result.success(refreshedBoard))),
        )
        val state = MutableStateFlow(authorizedState())
        actions(
            state = state,
            shiftRepository = repository,
            inspectionRepository = inspection,
            automaticLoadRetryDelayMillis = 1_000,
            scope = backgroundScope,
        )
        val activation = completedActivationObservation()
        inspection.emit(activation)
        runCurrent()

        assertEquals(activation, state.value.shiftPlanningObservation)
        assertFalse(state.value.isRefreshingShiftsAfterActivation)
        assertTrue(state.value.shiftsFeed.isEmpty())
        assertEquals(null, state.value.updatedShiftBoardActivationRequestId)
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(refreshedBoard, state.value.shiftsFeed)
        assertEquals(activation.id, state.value.updatedShiftBoardActivationRequestId)
        assertFalse(state.value.isRefreshingShiftsAfterActivation)
    }

    @Test
    fun `only a publishing read for the current activation confirms its board update`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val oldRead = CompletableDeferred<List<ShiftAssignment>>()
        val currentRead = CompletableDeferred<List<ShiftAssignment>>()
        val reads = ArrayDeque(listOf(oldRead, currentRead))
        val repository = object : ShiftRepository {
            override suspend fun getAllShifts(): List<ShiftAssignment> = reads.removeFirst().await()
        }
        val state = MutableStateFlow(authorizedState())
        actions(state, shiftRepository = repository, inspectionRepository = inspection, scope = backgroundScope)
        val old = completedActivationObservation()
        inspection.emit(old)
        runCurrent()
        val current = old.copy(id = "new-activation", requestedAtMillis = old.requestedAtMillis + 1)
        inspection.emit(current)
        runCurrent()
        oldRead.complete(listOf(shift("superseded")))
        runCurrent()

        assertEquals(current, state.value.shiftPlanningObservation)
        assertEquals(null, state.value.updatedShiftBoardActivationRequestId)
        assertTrue(state.value.isRefreshingShiftsAfterActivation)
        val refreshedBoard = listOf(shift("published-by-current-read"))
        currentRead.complete(refreshedBoard)
        runCurrent()

        assertEquals(refreshedBoard, state.value.shiftsFeed)
        assertEquals(current.id, state.value.updatedShiftBoardActivationRequestId)
    }

    @Test
    fun `same completed activation can confirm its board again in a new session`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val firstBoard = listOf(shift("first-session"))
        val secondBoard = listOf(shift("second-session"))
        val repository = CountingShiftRepository(ArrayDeque(listOf(firstBoard, secondBoard)))
        val state = MutableStateFlow(authorizedState())
        actions(state, shiftRepository = repository, inspectionRepository = inspection, scope = backgroundScope)
        val activation = completedActivationObservation()
        inspection.emit(activation)
        runCurrent()
        assertEquals(firstBoard, state.value.shiftsFeed)
        assertEquals(activation.id, state.value.updatedShiftBoardActivationRequestId)

        state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
        assertEquals(null, state.value.updatedShiftBoardActivationRequestId)
        runCurrent()
        state.value = authorizedState().copy(sessionEpoch = state.value.sessionEpoch + 1)
        runCurrent()

        assertEquals(2, repository.readCount)
        assertEquals(secondBoard, state.value.shiftsFeed)
        assertEquals(activation.id, state.value.updatedShiftBoardActivationRequestId)
    }

    @Test
    fun `the newest board refresh owns the activation guard even when the planning observation changes`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val planning = RecordingPlanningRepository()
        val firstRead = CompletableDeferred<List<ShiftAssignment>>()
        val latestRead = CompletableDeferred<List<ShiftAssignment>>()
        val reads = ArrayDeque(listOf(firstRead, latestRead))
        val repository = object : ShiftRepository {
            override suspend fun getAllShifts(): List<ShiftAssignment> = reads.removeFirst().await()
        }
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            shiftRepository = repository,
            planningRepository = planning,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )

        inspection.emit(completedActivationObservation())
        runCurrent()
        assertTrue(state.value.isRefreshingShiftsAfterActivation)
        val latestObservation = completedPreviewObservation().copy(requestedAtMillis = 2)
        inspection.emit(latestObservation)
        runCurrent()
        assertEquals(latestObservation, state.value.shiftPlanningObservation)
        actions.submitShiftPlanningRequest(2027, 2027)
        actions.stageLatestShiftPlanningPreview()
        runCurrent()
        assertTrue(planning.requests.isEmpty())

        actions.refreshShifts()
        runCurrent()
        firstRead.complete(listOf(shift("superseded")))
        runCurrent()
        assertTrue(state.value.isLoadingShifts)
        assertTrue(state.value.isRefreshingShiftsAfterActivation)
        assertTrue(state.value.shiftsFeed.isEmpty())

        val updatedBoard = listOf(shift("published"))
        latestRead.complete(updatedBoard)
        runCurrent()
        assertFalse(state.value.isLoadingShifts)
        assertFalse(state.value.isRefreshingShiftsAfterActivation)
        assertEquals(updatedBoard, state.value.shiftsFeed)
        assertEquals(latestObservation, state.value.shiftPlanningObservation)
        assertEquals(null, state.value.updatedShiftBoardActivationRequestId)
        actions.submitShiftPlanningRequest(2027, 2027)
        runCurrent()
        assertEquals(ShiftPlanningRequestIntent.Preview, planning.requests.single().intent)
    }

    @Test
    fun `an activation read failure releases planning even after a missing observation`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val planning = RecordingPlanningRepository()
        val finished = CompletableDeferred<Unit>()
        val repository = object : ShiftRepository {
            override suspend fun getAllShifts(): List<ShiftAssignment> {
                finished.await()
                throw IOException("board unavailable")
            }
        }
        val messages = mutableListOf<Int>()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            shiftRepository = repository,
            planningRepository = planning,
            inspectionRepository = inspection,
            emitMessage = messages::add,
            scope = backgroundScope,
        )

        inspection.emit(completedActivationObservation())
        runCurrent()
        inspection.emit(null)
        runCurrent()
        assertEquals(null, state.value.shiftPlanningObservation)
        assertTrue(state.value.isRefreshingShiftsAfterActivation)
        actions.submitShiftPlanningRequest(2027, 2027)
        assertTrue(planning.requests.isEmpty())

        finished.complete(Unit)
        runCurrent()
        assertFalse(state.value.isLoadingShifts)
        assertFalse(state.value.isRefreshingShiftsAfterActivation)
        assertEquals(listOf(R.string.feedback_unable_load_data), messages)
        actions.submitShiftPlanningRequest(2027, 2027)
        runCurrent()
        assertEquals(ShiftPlanningRequestIntent.Preview, planning.requests.single().intent)
    }

    @Test
    fun `revoked admin session cannot publish a later planning observation`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val shiftRepository = CountingShiftRepository()
        val state = MutableStateFlow(authorizedState())
        actions(
            state = state,
            shiftRepository = shiftRepository,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        runCurrent()

        state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
        runCurrent()
        inspection.emit(completedActivationObservation())
        runCurrent()

        assertEquals(0, shiftRepository.readCount)
        assertEquals(null, state.value.shiftPlanningObservation)
    }

    @Test
    fun `another administrator cannot replace the selected request or its preview binding`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val planning = RecordingPlanningRepository()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        runCurrent()
        actions.submitShiftPlanningRequest(2026, 2027)
        runCurrent()
        val request = planning.requests.single()
        val own = completedPreviewObservation().copy(id = request.id, bundleId = request.bundleId)
        inspection.emit(own.copy(status = ShiftPlanningRequestStatus.PROCESSING, completedSummary = null))
        runCurrent()
        repeat(30) { index ->
            inspection.emit(completedPreviewObservation().copy(
                id = "other-$index",
                requestedByUserId = "admin-b",
                requestedAtMillis = 100L + index,
            ))
        }
        runCurrent()
        assertEquals(request.id, state.value.shiftPlanningObservation?.id)
        assertEquals(ShiftPlanningRequestStatus.PROCESSING, state.value.shiftPlanningObservation?.status)
        assertTrue(inspection.subscriptions.contains("admin" to request.id))

        inspection.emit(own)
        runCurrent()
        actions.stageLatestShiftPlanningPreview()
        runCurrent()

        val staged = planning.requests.last().intent as ShiftPlanningRequestIntent.Stage
        assertEquals(request.id, staged.preview.sourceRequestId)
        assertEquals(own.completedSummary?.bundleDigest, staged.preview.bundleDigest)
    }

    @Test
    fun `preview stays exclusive from acknowledgment through missing snapshots until the matching result`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val planning = RecordingPlanningRepository()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        val previous = completedPreviewObservation()
        inspection.emit(previous)
        runCurrent()

        actions.submitShiftPlanningRequest(2027, 2027)
        assertTrue(state.value.isSubmittingShiftPlanningRequest)
        actions.submitShiftPlanningRequest(2027, 2027)
        runCurrent()
        val request = planning.requests.single()
        assertFalse(state.value.isSubmittingShiftPlanningRequest)
        assertEquals(request.id, state.value.activeShiftPlanningPreviewRequestId)
        assertEquals(previous, state.value.shiftPlanningObservation)

        actions.stageLatestShiftPlanningPreview()
        actions.submitShiftPlanningRequest(2027, 2027)
        runCurrent()
        assertEquals(listOf(request), planning.requests)

        val processing = previous.copy(
            id = request.id,
            bundleId = request.bundleId,
            requestedAtMillis = previous.requestedAtMillis + 1,
            status = ShiftPlanningRequestStatus.PROCESSING,
            completedSummary = null,
        )
        inspection.emit(processing)
        runCurrent()
        assertEquals(processing, state.value.shiftPlanningObservation)
        inspection.emit(null)
        runCurrent()
        assertEquals(processing, state.value.shiftPlanningObservation)
        assertEquals(request.id, state.value.activeShiftPlanningPreviewRequestId)
        actions.submitShiftPlanningRequest(2027, 2027)
        runCurrent()
        assertEquals(listOf(request), planning.requests)

        val failed = processing.copy(status = ShiftPlanningRequestStatus.FAILED)
        inspection.emit(failed)
        runCurrent()
        assertEquals(failed, state.value.shiftPlanningObservation)
        assertEquals(null, state.value.activeShiftPlanningPreviewRequestId)
        actions.submitShiftPlanningRequest(2027, 2027)
        runCurrent()
        val retry = planning.requests.last()
        assertEquals(2, planning.requests.size)
        assertTrue(retry.id != request.id)
        assertEquals(retry.id, state.value.activeShiftPlanningPreviewRequestId)

        val completed = previous.copy(
            id = retry.id,
            bundleId = retry.bundleId,
            requestedAtMillis = processing.requestedAtMillis + 1,
        )
        inspection.emit(completed)
        runCurrent()
        assertEquals(completed, state.value.shiftPlanningObservation)
        assertEquals(null, state.value.activeShiftPlanningPreviewRequestId)
        actions.stageLatestShiftPlanningPreview()
        runCurrent()
        val stage = planning.requests.last().intent as ShiftPlanningRequestIntent.Stage
        assertEquals(retry.id, stage.preview.sourceRequestId)
    }

    @Test
    fun `a stage acknowledgement cannot replace a discovered preview and changing environment clears it`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val started = CompletableDeferred<ShiftPlanningRequest>()
        val acknowledge = CompletableDeferred<Unit>()
        val planning = object : ShiftPlanningRequestRepository {
            override suspend fun submitShiftPlanningRequest(request: ShiftPlanningRequest): ShiftPlanningRequest {
                started.complete(request)
                acknowledge.await()
                return request
            }
        }
        val state = MutableStateFlow(authorizedState().copy(sessionEnvironment = "develop"))
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        val completed = completedPreviewObservation()
        inspection.emit(completed)
        runCurrent()
        actions.stageLatestShiftPlanningPreview()
        val staged = started.await()

        val external = completed.copy(
            id = "external-preview",
            requestedAtMillis = completed.requestedAtMillis + 1L,
            status = ShiftPlanningRequestStatus.REQUESTED,
            completedSummary = null,
        )
        inspection.emit(external)
        runCurrent()
        acknowledge.complete(Unit)
        runCurrent()
        assertFalse(state.value.isSubmittingShiftPlanningRequest)
        assertEquals(external.id, state.value.activeShiftPlanningPreviewRequestId)
        assertEquals(external.id, inspection.subscriptions.last().second)
        assertTrue(inspection.subscriptions.none { it.second == staged.id })

        val admin = state.value.mode as SessionMode.Authorized
        val transition = resolveAuthorizedSessionAccessTransition(
            currentMode = admin,
            currentEnvironment = state.value.sessionEnvironment,
            principal = admin.principal,
            member = admin.member,
            resolvedEnvironment = "production",
        )
        state.value = state.value.clearCommunitySessionStateIfInvalidated(transition)
            .reconcileAuthorizedShiftState(transition).copy(sessionEnvironment = "production")
        assertEquals(null, state.value.activeShiftPlanningPreviewRequestId)
        assertEquals(null, state.value.shiftPlanningObservation)
        inspection.emit(null)
        runCurrent()
        assertEquals("production", inspection.environments.last())
        assertEquals(null, inspection.subscriptions.last().second)
    }

    @Test
    fun `new own activation remains discoverable after the selected stage completes`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val planning = RecordingPlanningRepository()
        val shifts = CountingShiftRepository()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            shiftRepository = shifts,
            scope = backgroundScope,
        )
        runCurrent()
        actions.submitShiftPlanningRequest(2026, 2027)
        runCurrent()
        inspection.emit(completedPreviewObservation().copy(id = planning.requests.single().id))
        runCurrent()
        actions.stageLatestShiftPlanningPreview()
        runCurrent()
        inspection.emit(completedPreviewObservation().copy(
            id = planning.requests.last().id,
            mode = ShiftPlanningMode.STAGE,
            requestedAtMillis = 2L,
        ))
        runCurrent()
        inspection.emit(completedActivationObservation().copy(requestedAtMillis = 3L))
        runCurrent()

        assertEquals("activate-request", state.value.shiftPlanningObservation?.id)
        assertEquals(1, shifts.readCount)
    }

    @Test
    fun `failed planning source reconnects without changing the authorized session`() = runTest {
        val inspection = ControlledPlanningInspectionRepository().apply { sourceFailuresRemaining = 1 }
        val state = MutableStateFlow(authorizedState())
        val session = state.value.mode
        actions(
            state = state,
            inspectionRepository = inspection,
            automaticLoadRetryDelayMillis = 1_000L,
            scope = backgroundScope,
        )
        runCurrent()
        inspection.emit(completedPreviewObservation())
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(completedPreviewObservation(), state.value.shiftPlanningObservation)
        assertEquals(2, inspection.subscriptions.size)
        assertEquals(session, state.value.mode)
        assertEquals(0L, state.value.sessionEpoch)
    }

    @Test
    fun `candidate load failure retries the same selected request and restores stage detail`() = runTest {
        val reference = ShiftPlanningCandidateReference("candidate-1", PLANNING_DIGEST, "revision-1", PLANNING_DIGEST, "develop")
        val candidate = ShiftPlanningCandidate("candidate-1", "revision-1", PLANNING_DIGEST, PLANNING_DIGEST, 0, 0, emptyList())
        val inspection = ControlledPlanningInspectionRepository().apply {
            candidateFailuresRemaining = 1
            this.candidate = candidate
        }
        val planning = RecordingPlanningRepository()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            automaticLoadRetryDelayMillis = 1_000L,
            scope = backgroundScope,
        )
        runCurrent()
        actions.submitShiftPlanningRequest(2026, 2027)
        runCurrent()
        val requestId = planning.requests.single().id
        inspection.emit(completedPreviewObservation().copy(
            id = requestId,
            mode = ShiftPlanningMode.STAGE,
            candidateReference = reference,
        ))
        runCurrent()
        assertEquals(null, state.value.shiftPlanningCandidate)
        assertFalse(state.value.isLoadingShiftPlanningCandidate)
        val beforeRetry = inspection.subscriptions.size
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals("admin" to requestId, inspection.subscriptions[beforeRetry])
        assertEquals(candidate, state.value.shiftPlanningCandidate)
        assertFalse(state.value.isLoadingShiftPlanningCandidate)
        assertTrue(inspection.candidateReads >= 2)
    }

    @Test
    fun `session change cancels a pending planning source retry`() = runTest {
        val inspection = ControlledPlanningInspectionRepository().apply { sourceFailuresRemaining = 1 }
        val state = MutableStateFlow(authorizedState())
        actions(
            state = state,
            inspectionRepository = inspection,
            automaticLoadRetryDelayMillis = 1_000L,
            scope = backgroundScope,
        )
        runCurrent()
        state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
        runCurrent()
        advanceTimeBy(10_000L)
        runCurrent()

        assertEquals(1, inspection.subscriptions.size)
        assertEquals(null, state.value.shiftPlanningObservation)
        assertTrue(state.value.mode is SessionMode.SignedOut)
    }

    @Test
    fun `new administrator and environment never inherit the previous request selection`() = runTest {
        val inspection = ControlledPlanningInspectionRepository()
        val planning = RecordingPlanningRepository()
        val state = MutableStateFlow(authorizedState().copy(sessionEnvironment = "develop"))
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        runCurrent()
        actions.submitShiftPlanningRequest(2026, 2027)
        runCurrent()
        assertEquals("admin" to planning.requests.single().id, inspection.subscriptions.last())

        val previousMode = state.value.mode as SessionMode.Authorized
        val nextMember = previousMode.member.copy(id = "admin-b", authUid = "auth-admin-b")
        state.value = state.value.copy(
            sessionEpoch = 1L,
            sessionEnvironment = "production",
            mode = previousMode.copy(
                principal = previousMode.principal.copy(uid = "auth-admin-b"),
                member = nextMember,
                authenticatedMember = nextMember,
            ),
        )
        runCurrent()
        inspection.emit(completedPreviewObservation().copy(id = planning.requests.single().id))
        runCurrent()

        assertEquals("admin-b" to null, inspection.subscriptions.last())
        assertEquals("production", inspection.environments.last())
        assertEquals(null, state.value.shiftPlanningObservation)
    }

    @Test
    fun `first shift failure retries automatically before showing feedback`() = runTest {
        val recovered = shift("recovered")
        val repository = QueuedShiftRepository(
            ArrayDeque(
                listOf(
                    Result.failure(IOException("temporary")),
                    Result.success(listOf(recovered)),
                ),
            ),
        )
        val state = MutableStateFlow(authorizedState())
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            shiftRepository = repository,
            emitMessage = messages::add,
            automaticLoadRetryDelayMillis = 10_000L,
        )

        actions.refreshShifts()
        runCurrent()
        assertTrue(state.value.hasShiftsLoadFailure)
        assertFalse(state.value.isLoadingShifts)
        assertEquals(emptyList<Int>(), messages)

        advanceTimeBy(10_000L)
        advanceUntilIdle()

        assertEquals(listOf(recovered), state.value.shiftsFeed)
        assertFalse(state.value.hasShiftsLoadFailure)
        assertEquals(emptyList<Int>(), messages)
    }

    @Test
    fun `manual board retry replaces the delayed retry and accepts a genuinely empty feed`() = runTest {
        val scheduledReads = ArrayDeque(
            listOf(
                Result.failure(IOException("offline")),
                Result.success(emptyList<ShiftAssignment>()),
            ),
        )
        val state = MutableStateFlow(authorizedState())
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            shiftRepository = QueuedShiftRepository(scheduledReads),
            emitMessage = messages::add,
            automaticLoadRetryDelayMillis = 10_000L,
        )

        actions.refreshShifts(showFailureMessage = false)
        runCurrent()
        assertTrue(state.value.hasShiftsLoadFailure)
        assertEquals(1, scheduledReads.size)

        actions.refreshShifts(showFailureMessage = false)
        advanceUntilIdle()

        assertTrue(scheduledReads.isEmpty())
        assertTrue(state.value.shiftsFeed.isEmpty())
        assertFalse(state.value.hasShiftsLoadFailure)
        assertFalse(state.value.isLoadingShifts)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `failed shift refresh preserves the last snapshot and reports load failure`() = runTest {
        val previous = shift("previous")
        val state = MutableStateFlow(authorizedState().copy(shiftsFeed = listOf(previous)))
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            shiftRepository = RejectingShiftRepository,
            emitMessage = messages::add,
        )

        actions.refreshShifts()
        advanceUntilIdle()

        assertEquals(listOf(previous), state.value.shiftsFeed)
        assertTrue(state.value.hasShiftsLoadFailure)
        assertFalse(state.value.isLoadingShifts)
        assertEquals(listOf(R.string.feedback_unable_load_data), messages)
    }

    @Test
    fun `stale shift refresh from a revoked session publishes nothing`() = runTest {
        val previous = shift("previous")
        val repository = SuspendedShiftRepository(listOf(shift("new")))
        val state = MutableStateFlow(authorizedState().copy(shiftsFeed = listOf(previous)))
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            shiftRepository = repository,
            emitMessage = messages::add,
        )

        actions.refreshShifts()
        runCurrent()
        repository.awaitReadStarted()
        state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
        repository.completeRead()
        advanceUntilIdle()

        assertTrue(state.value.mode is SessionMode.SignedOut)
        assertEquals(emptyList<ShiftAssignment>(), state.value.shiftsFeed)
        assertFalse(state.value.hasShiftsLoadFailure)
        assertEquals(emptyList<Int>(), messages)
    }

    @Test
    fun `failure of a replaced board read does not replace the current success`() = runTest {
        val discardedRead = CompletableDeferred<List<ShiftAssignment>>()
        val current = shift("current")
        var reads = 0
        val repository = object : ShiftRepository {
            override suspend fun getAllShifts(): List<ShiftAssignment> =
                if (++reads == 1) discardedRead.await() else listOf(current)
        }
        val state = MutableStateFlow(authorizedState())
        val messages = mutableListOf<Int>()
        val actions = actions(state = state, shiftRepository = repository, emitMessage = messages::add)

        actions.refreshShifts()
        runCurrent()
        actions.refreshShifts()
        runCurrent()
        discardedRead.completeExceptionally(IOException("late failure"))
        advanceUntilIdle()

        assertEquals(listOf(current), state.value.shiftsFeed)
        assertFalse(state.value.hasShiftsLoadFailure)
        assertFalse(state.value.isLoadingShifts)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `cancelled board read neither creates nor clears the recorded failure`() = runTest {
        val repository = QueuedShiftRepository(
            ArrayDeque(
                listOf(
                    Result.failure(CancellationException("first read cancelled")),
                    Result.failure(IOException("offline")),
                    Result.failure(CancellationException("retry cancelled")),
                ),
            ),
        )
        val state = MutableStateFlow(authorizedState())
        val messages = mutableListOf<Int>()
        val actions = actions(state = state, shiftRepository = repository, emitMessage = messages::add)

        actions.refreshShifts(showFailureMessage = false)
        runCurrent()
        assertFalse(state.value.hasShiftsLoadFailure)

        actions.refreshShifts(showFailureMessage = false)
        runCurrent()
        assertTrue(state.value.hasShiftsLoadFailure)

        actions.refreshShifts(showFailureMessage = false)
        advanceUntilIdle()
        assertTrue(state.value.hasShiftsLoadFailure)
        assertFalse(state.value.isLoadingShifts)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `confirmed swap create clears submitted draft even when secondary refresh fails`() = runTest {
        val requestedShift = shift("requested", memberId = "admin")
        val candidateShift = shift("candidate", memberId = "member-2", dateMillis = 2_000_000_000L)
        val draft = ShiftSwapDraft(shiftId = requestedShift.id, reason = "Cambio")
        val state = MutableStateFlow(
            authorizedState().copy(
                shiftsFeed = listOf(requestedShift, candidateShift),
                shiftSwapDraft = draft,
            ),
        )
        val messages = mutableListOf<Int>()
        var didSucceed = false
        val swapRepository = ConfirmingCreateThenRejectingReadSwapRepository()
        val actions = actions(
            state = state,
            shiftRepository = RejectingShiftRepository,
            swapRepository = swapRepository,
            emitMessage = messages::add,
        )

        actions.saveShiftSwapRequest { didSucceed = true }
        advanceUntilIdle()

        assertTrue(didSucceed)
        assertEquals(ShiftSwapDraft(), state.value.shiftSwapDraft)
        assertEquals(mapOf("request" to requestedShift.id), state.value.acknowledgedShiftSwapCreates)
        assertFalse(state.value.isSavingShiftSwapRequest)
        assertEquals(listOf(requestedShift, candidateShift), state.value.shiftsFeed)
        assertEquals(R.string.feedback_unable_load_data, messages.last())

        state.value = state.value.copy(shiftSwapDraft = draft)
        actions.saveShiftSwapRequest()
        advanceUntilIdle()

        assertEquals(1, swapRepository.createCalls)
    }

    @Test
    fun `remote create readback reconciles projection and still blocks duplicate open request`() = runTest {
        val requestedShift = shift("shift", memberId = "admin")
        val candidateShift = shift("candidate", memberId = "member-2", dateMillis = 2_000_000_000L)
        val remoteRequest = swapRequest()
        val draft = ShiftSwapDraft(shiftId = requestedShift.id, reason = "Cambio")
        val swapRepository = ConfirmingCreateThenReadingSwapRepository(remoteRequest)
        val state = MutableStateFlow(
            authorizedState().copy(
                shiftsFeed = listOf(requestedShift, candidateShift),
                shiftSwapDraft = draft,
            ),
        )
        val actions = actions(
            state = state,
            shiftRepository = StaticShiftRepository(listOf(requestedShift, candidateShift)),
            swapRepository = swapRepository,
        )

        actions.saveShiftSwapRequest()
        advanceUntilIdle()

        assertEquals(emptyMap<String, String>(), state.value.acknowledgedShiftSwapCreates)
        assertEquals(listOf(remoteRequest), state.value.shiftSwapRequests)

        state.value = state.value.copy(shiftSwapDraft = draft)
        actions.saveShiftSwapRequest()
        advanceUntilIdle()

        assertEquals(1, swapRepository.createCalls)
        assertEquals(listOf(remoteRequest), state.value.shiftSwapRequests)
    }

    @Test
    fun `a queued swap request cannot open at the shift start but a submitted request remains checkable`() {
        val market = shift("market", type = ShiftType.MARKET)
        val state = MutableStateFlow(authorizedState().copy(
            sessionEpoch = 5L,
            nowOverrideMillis = market.dateMillis - 1L,
            shiftsFeed = listOf(market),
        ))
        val forms = SessionFormActions(state) { error("Opening the draft is silent") }
        assertFalse(forms.startCreatingShiftSwap(market.id, expectedSessionEpoch = 4L))
        assertTrue(forms.startCreatingShiftSwap(market.id, expectedSessionEpoch = 5L))
        assertEquals(ShiftSwapDraft(market.id), state.value.shiftSwapDraft)

        forms.clearShiftSwapDraft()
        val started = state.value.copy(nowOverrideMillis = market.dateMillis)
        state.value = started
        assertFalse(forms.startCreatingShiftSwap(market.id, expectedSessionEpoch = 5L))
        assertEquals(started, state.value)

        val receipt = ShiftSwapSubmission(1L, ShiftSwapDraft(market.id, "Existing submission"), ShiftSwapSubmissionStatus.UNCONFIRMED)
        state.value = started.copy(shiftSwapSubmissions = mapOf(market.id to receipt))
        assertTrue(forms.startCreatingShiftSwap(market.id, expectedSessionEpoch = 5L))
        assertEquals(receipt.draft, state.value.shiftSwapDraft)
    }

    @Test
    fun `saving at the exact start or expiring while queued never sends and preserves the draft and prior receipts`() = runTest {
        val market = shift("market", type = ShiftType.MARKET)
        val future = shift("future", memberId = "member-2", dateMillis = market.dateMillis + 1_000L, type = ShiftType.MARKET)
        val draft = ShiftSwapDraft(market.id, "Compromiso personal")
        val prior = ShiftSwapSubmission(40L, ShiftSwapDraft("prior"), ShiftSwapSubmissionStatus.UNCONFIRMED)
        val initial = authorizedState().copy(
            shiftsFeed = listOf(market, future),
            shiftSwapDraft = draft,
            shiftSwapSubmissions = mapOf(prior.draft.shiftId to prior),
        )
        val state = MutableStateFlow(initial.copy(nowOverrideMillis = market.dateMillis))
        val repository = ControlledSwapSubmissionRepository()
        var wallClock = market.dateMillis - 1L
        val actions = actions(
            state = state,
            swapRepository = repository,
            nowMillisProvider = { wallClock },
            emitMessage = { error("Local expiry must not report a send failure") },
        )

        actions.saveShiftSwapRequest { error("No request was created") }
        advanceUntilIdle()
        assertEquals(initial.copy(nowOverrideMillis = market.dateMillis), state.value)
        assertTrue(repository.creates.isEmpty())

        state.value = initial
        actions.saveShiftSwapRequest { error("No request was created") }
        assertEquals(ShiftSwapSubmissionStatus.SENDING, state.value.shiftSwapSubmissions[market.id]?.status)
        wallClock = market.dateMillis
        advanceUntilIdle()

        assertEquals(initial, state.value)
        assertTrue(repository.creates.isEmpty())
        assertTrue(repository.reads.isEmpty())
    }

    @Test
    fun `uncertain swap create retains draft and only checks for a matching open request`() = runTest {
        val draft = ShiftSwapDraft("shift", "Compromiso personal")
        val initial = swapSubmissionState(draft)
        val state = MutableStateFlow(initial)
        val messages = mutableListOf<Int>()
        val repository = ControlledSwapSubmissionRepository()
        val actions = actions(state = state, swapRepository = repository, emitMessage = messages::add)
        val form = SessionFormActions(state, emitMessage = messages::add)
        var successCalls = 0

        actions.saveShiftSwapRequest { successCalls++ }
        runCurrent()
        assertTrue(state.value.isSavingShiftSwapRequest)
        form.clearShiftSwapDraft()
        form.startCreatingShiftSwap(draft.shiftId)
        actions.saveShiftSwapRequest { successCalls++ }
        repository.created.completeExceptionally(RepositoryException(RepositoryErrorKind.UNAVAILABLE, "create"))
        runCurrent()

        val receipt = state.value.shiftSwapSubmissions.getValue(draft.shiftId)
        assertEquals(draft, receipt.draft)
        assertEquals(ShiftSwapSubmissionStatus.UNCONFIRMED, receipt.status)
        assertFalse(state.value.isSavingShiftSwapRequest)
        assertEquals(draft, state.value.shiftSwapDraft)
        form.onShiftSwapDraftChanged(draft.copy(reason = "A different reason"))
        assertEquals(draft, state.value.shiftSwapDraft)
        actions.saveShiftSwapRequest()
        actions.checkShiftSwapSubmission(draft.shiftId, receipt.receiptId + 1)
        runCurrent()
        assertEquals(1, repository.creates.size)
        assertTrue(repository.reads.isEmpty())

        val matching = swapRequest()
        actions.checkShiftSwapSubmission(draft.shiftId, receipt.receiptId)
        actions.checkShiftSwapSubmission(draft.shiftId, receipt.receiptId)
        runCurrent()
        assertEquals(ShiftSwapSubmissionStatus.CHECKING, state.value.shiftSwapSubmissions[draft.shiftId]?.status)
        repository.reads.single().complete(
            listOf(
                matching.copy(id = "other-shift", requestedShiftId = "other"),
                matching.copy(id = "other-member", requesterUserId = "other"),
                matching.copy(id = "closed", status = ShiftSwapRequestStatus.CANCELLED),
            ),
        )
        runCurrent()
        assertEquals(ShiftSwapSubmissionStatus.NOT_FOUND, state.value.shiftSwapSubmissions[draft.shiftId]?.status)
        actions.saveShiftSwapRequest()

        actions.checkShiftSwapSubmission(draft.shiftId, receipt.receiptId)
        runCurrent()
        repository.reads[1].completeExceptionally(RepositoryException(RepositoryErrorKind.UNAVAILABLE, "read"))
        runCurrent()
        assertEquals(ShiftSwapSubmissionStatus.CHECK_FAILED, state.value.shiftSwapSubmissions[draft.shiftId]?.status)
        actions.saveShiftSwapRequest()

        actions.checkShiftSwapSubmission(draft.shiftId, receipt.receiptId)
        runCurrent()
        repository.reads[2].complete(listOf(matching))
        runCurrent()
        assertEquals(ShiftSwapSubmissionStatus.FOUND, state.value.shiftSwapSubmissions[draft.shiftId]?.status)
        actions.saveShiftSwapRequest()
        runCurrent()

        assertEquals(listOf(draft), repository.creates)
        assertEquals(3, repository.reads.size)
        assertEquals(initial.shiftSwapRequests, state.value.shiftSwapRequests)
        assertEquals(initial.shiftsFeed, state.value.shiftsFeed)
        assertEquals(0, successCalls)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `definitive create rejection uses a dismissible dialog and invalid acknowledgement blocks resend`() = runTest {
        val draft = ShiftSwapDraft("shift", "Compromiso personal")
        val cases = listOf(
            ShiftSwapCreateRejected(ShiftSwapCreateRejected.NO_CANDIDATES) to false,
            ShiftSwapCreateRejected("invalid_shift_data") to false,
            RepositoryException(RepositoryErrorKind.PERMISSION_DENIED, "create") to false,
            RepositoryException(RepositoryErrorKind.INVALID_DATA, "create") to true,
            RepositoryException(RepositoryErrorKind.UNKNOWN, "create") to true,
        )
        for ((failure, isUnconfirmed) in cases) {
            val state = MutableStateFlow(swapSubmissionState(draft))
            val repository = ControlledSwapSubmissionRepository()
            val messages = mutableListOf<Int>()
            val actions = actions(state = state, swapRepository = repository, emitMessage = messages::add)
            val form = SessionFormActions(state, emitMessage = messages::add)
            actions.saveShiftSwapRequest()
            runCurrent()
            repository.created.completeExceptionally(failure)
            runCurrent()

            assertEquals(draft, state.value.shiftSwapDraft)
            assertFalse(state.value.isSavingShiftSwapRequest)
            if (isUnconfirmed) {
                assertEquals(ShiftSwapSubmissionStatus.UNCONFIRMED, state.value.shiftSwapSubmissions[draft.shiftId]?.status)
                assertEquals(null, state.value.shiftSwapCreateRejection)
            } else {
                assertTrue(state.value.shiftSwapSubmissions.isEmpty())
                val rejection = checkNotNull(state.value.shiftSwapCreateRejection)
                assertEquals((failure as? ShiftSwapCreateRejected)?.code, rejection.code)
                form.dismissShiftSwapCreateRejection(rejection.id + 1)
                assertEquals(rejection, state.value.shiftSwapCreateRejection)
                actions.saveShiftSwapRequest()
                runCurrent()
                form.dismissShiftSwapCreateRejection(rejection.id)
                assertEquals(null, state.value.shiftSwapCreateRejection)
                assertEquals(draft, state.value.shiftSwapDraft)
                val correctedDraft = draft.copy(reason = "Changed reason")
                form.onShiftSwapDraftChanged(correctedDraft)
                assertEquals(correctedDraft, state.value.shiftSwapDraft)
            }
            assertEquals(listOf(draft), repository.creates)
            assertTrue(repository.reads.isEmpty())
            assertTrue(messages.isEmpty())
        }
    }

    @Test
    fun `locally empty candidates use the same dialog without calling create`() = runTest {
        val draft = ShiftSwapDraft("shift")
        val initial = swapSubmissionState(draft)
        val state = MutableStateFlow(initial.copy(shiftsFeed = initial.shiftsFeed.take(1)))
        val repository = ControlledSwapSubmissionRepository()
        val messages = mutableListOf<Int>()
        val actions = actions(state = state, swapRepository = repository, emitMessage = messages::add)
        val form = SessionFormActions(state, emitMessage = messages::add)

        actions.saveShiftSwapRequest()
        advanceUntilIdle()
        val rejection = checkNotNull(state.value.shiftSwapCreateRejection)
        assertEquals(ShiftSwapCreateRejected.NO_CANDIDATES, rejection.code)
        form.dismissShiftSwapCreateRejection(rejection.id)

        assertEquals(draft, state.value.shiftSwapDraft)
        assertEquals(null, state.value.shiftSwapCreateRejection)
        assertFalse(state.value.isSavingShiftSwapRequest)
        assertTrue(state.value.shiftSwapSubmissions.isEmpty())
        assertTrue(repository.creates.isEmpty())
        assertTrue(repository.reads.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `late definitive rejection cannot open a dialog on an identical reopened draft`() = runTest {
        val draft = ShiftSwapDraft("shift")
        val state = MutableStateFlow(swapSubmissionState(draft))
        val repository = ControlledSwapSubmissionRepository()
        val messages = mutableListOf<Int>()
        val actions = actions(state = state, swapRepository = repository, emitMessage = messages::add)
        val form = SessionFormActions(state, emitMessage = messages::add)

        actions.saveShiftSwapRequest()
        runCurrent()
        assertTrue(state.value.isSavingShiftSwapRequest)
        form.clearShiftSwapDraft()
        form.startCreatingShiftSwap(draft.shiftId)
        assertEquals(draft, state.value.shiftSwapDraft)
        repository.created.completeExceptionally(ShiftSwapCreateRejected(ShiftSwapCreateRejected.NO_CANDIDATES))
        advanceUntilIdle()

        assertEquals(draft, state.value.shiftSwapDraft)
        assertEquals(null, state.value.shiftSwapCreateRejection)
        assertTrue(state.value.shiftSwapSubmissions.isEmpty())
        assertEquals(listOf(draft), repository.creates)
        assertTrue(repository.reads.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `same actor authorization epoch keeps a create receipt and fences stale dispatch and publication`() = runTest {
        val draft = ShiftSwapDraft("shift", "Compromiso personal")
        val initial = swapSubmissionState(draft).copy(sessionEnvironment = "develop")
        val state = MutableStateFlow(initial)
        val repository = ControlledSwapSubmissionRepository()
        val actions = actions(state = state, swapRepository = repository)
        val currentMode = initial.mode as SessionMode.Authorized
        val ordinaryMember = currentMode.member.copy(roles = setOf(MemberRole.MEMBER))
        val revokeAdmin = resolveAuthorizedSessionAccessTransition(
            currentMode, "develop", currentMode.principal, ordinaryMember, "develop",
        )

        actions.saveShiftSwapRequest()
        runCurrent()
        val sending = state.value.shiftSwapSubmissions.getValue(draft.shiftId)
        assertEquals(ShiftSwapSubmissionStatus.SENDING, sending.status)

        state.value = state.value.reconcileAuthorizedShiftState(revokeAdmin).copy(
            mode = currentMode.copy(member = ordinaryMember, authenticatedMember = ordinaryMember),
        )
        assertEquals(sending.copy(status = ShiftSwapSubmissionStatus.UNCONFIRMED), state.value.shiftSwapSubmissions[draft.shiftId])
        repository.created.complete("late-response")
        actions.saveShiftSwapRequest()
        runCurrent()
        assertEquals(listOf(draft), repository.creates)
        assertTrue(state.value.acknowledgedShiftSwapCreates.isEmpty())
        assertTrue(repository.reads.isEmpty())

        actions.checkShiftSwapSubmission(draft.shiftId, sending.receiptId)
        state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
        runCurrent()
        assertTrue(state.value.shiftSwapSubmissions.isEmpty())
        assertTrue(repository.reads.isEmpty())
    }

    @Test
    fun `scheduled swap create never reaches repository after environment changes`() = runTest {
        val draft = ShiftSwapDraft("shift", "Compromiso personal")
        val initial = swapSubmissionState(draft).copy(sessionEnvironment = "develop")
        val state = MutableStateFlow(initial)
        val repository = ControlledSwapSubmissionRepository()
        val actions = actions(state = state, swapRepository = repository)
        val mode = initial.mode as SessionMode.Authorized
        val switchedEnvironment = resolveAuthorizedSessionAccessTransition(
            mode, "develop", mode.principal, mode.member, "production",
        )

        actions.saveShiftSwapRequest()
        assertTrue(state.value.isSavingShiftSwapRequest)
        state.value = state.value.reconcileAuthorizedShiftState(switchedEnvironment).copy(sessionEnvironment = "production")
        runCurrent()

        assertTrue(repository.creates.isEmpty())
        assertTrue(state.value.shiftSwapSubmissions.isEmpty())
        assertFalse(state.value.isSavingShiftSwapRequest)
    }

    @Test
    fun `settings calendar failure is handled once after the scheduled retry`() = runTest {
        val state = MutableStateFlow(authorizedState())
        val messages = mutableListOf<Int>()
        val failedReadRevisions = mutableListOf<Long>()
        val actions = actions(
            state = state,
            calendarRepository = ConfirmingThenRejectingReadCalendarRepository(),
            emitMessage = messages::add,
            automaticLoadRetryDelayMillis = 1_000,
        )

        actions.refreshDeliveryCalendar { revision ->
            failedReadRevisions += revision
            true
        }
        runCurrent()
        assertTrue(failedReadRevisions.isEmpty())
        assertTrue(messages.isEmpty())

        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(listOf(state.value.deliveryCalendarReadRevision), failedReadRevisions)
        assertTrue(messages.isEmpty())
        assertFalse(state.value.isLoadingDeliveryCalendar)
    }

    @Test
    fun `calendar read keeps generic feedback when settings no longer handles the failure`() = runTest {
        val state = MutableStateFlow(authorizedState())
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            calendarRepository = ConfirmingThenRejectingReadCalendarRepository(),
            emitMessage = messages::add,
            automaticLoadRetryDelayMillis = 1_000,
        )

        actions.refreshDeliveryCalendar { false }
        advanceUntilIdle()

        assertEquals(listOf(R.string.feedback_unable_load_data), messages)
        assertFalse(state.value.isLoadingDeliveryCalendar)
    }

    @Test
    fun `newer calendar refresh supersedes a pending settings retry and its callback`() = runTest {
        val state = MutableStateFlow(authorizedState())
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            calendarRepository = ConfirmingThenRejectingReadCalendarRepository(),
            emitMessage = messages::add,
            automaticLoadRetryDelayMillis = 1_000,
        )

        actions.refreshDeliveryCalendar { error("Obsolete Settings read must not report") }
        runCurrent()
        actions.refreshDeliveryCalendar()
        advanceUntilIdle()

        assertEquals(listOf(R.string.feedback_unable_load_data), messages)
        assertFalse(state.value.isLoadingDeliveryCalendar)
    }

    @Test
    fun `successful calendar read supersedes a previously reported failure even with the same snapshot`() = runTest {
        val state = MutableStateFlow(authorizedState().copy(defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY))
        var rejectRead = true
        val actions = actions(
            state = state,
            calendarRepository = object : DeliveryCalendarRepository by StaticCalendarRepository {
                override suspend fun getAllOverrides(): List<DeliveryCalendarOverride> {
                    if (rejectRead) throw IOException("calendar read failed")
                    return emptyList()
                }
            },
        )
        var failedRevision: Long? = null

        actions.refreshDeliveryCalendar { revision ->
            failedRevision = revision
            true
        }
        runCurrent()
        assertEquals(state.value.deliveryCalendarReadRevision, failedRevision)

        rejectRead = false
        actions.refreshDeliveryCalendar()
        runCurrent()

        assertTrue(state.value.deliveryCalendarReadRevision > requireNotNull(failedRevision))
        assertEquals(emptyList<DeliveryCalendarOverride>(), state.value.deliveryCalendarOverrides)
        assertEquals(DeliveryWeekday.WEDNESDAY, state.value.defaultDeliveryDayOfWeek)
        assertFalse(state.value.isLoadingDeliveryCalendar)
    }

    @Test
    fun `confirmed calendar write applies locally before a failed secondary refresh`() = runTest {
        val existing = calendarOverride("2026-W30", DeliveryWeekday.WEDNESDAY)
        val state = MutableStateFlow(
            authorizedState().copy(
                defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
                deliveryCalendarOverrides = listOf(existing),
            ),
        )
        val messages = mutableListOf<Int>()
        var didSucceed = false
        val repository = ConfirmingThenRejectingReadCalendarRepository()
        val actions = actions(
            state = state,
            calendarRepository = repository,
            emitMessage = messages::add,
        )

        actions.saveDeliveryCalendarOverride(
            weekKey = "2026-W31",
            weekday = DeliveryWeekday.FRIDAY,
            updatedByUserId = "admin",
        ) { didSucceed = true }
        advanceUntilIdle()

        assertTrue(didSucceed)
        assertEquals(listOf("2026-W30", "2026-W31"), state.value.deliveryCalendarOverrides.map { it.weekKey })
        assertFalse(state.value.isSavingDeliveryCalendar)
        assertEquals(R.string.feedback_unable_load_data, messages.last())
    }

    @Test
    fun `rejected calendar write preserves snapshot and leaves the editor callback pending`() = runTest {
        val existing = calendarOverride("2026-W30", DeliveryWeekday.WEDNESDAY)
        val state = MutableStateFlow(
            authorizedState().copy(
                defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
                deliveryCalendarOverrides = listOf(existing),
            ),
        )
        val messages = mutableListOf<Int>()
        var didSucceed = false
        val actions = actions(
            state = state,
            calendarRepository = RejectingCalendarWriteRepository,
            emitMessage = messages::add,
        )

        actions.saveDeliveryCalendarOverride(
            weekKey = "2026-W31",
            weekday = DeliveryWeekday.FRIDAY,
            updatedByUserId = "admin",
        ) { didSucceed = true }
        advanceUntilIdle()

        assertFalse(didSucceed)
        assertEquals(listOf(existing), state.value.deliveryCalendarOverrides)
        assertFalse(state.value.isSavingDeliveryCalendar)
        assertEquals(R.string.feedback_unable_save_changes, messages.last())
    }

    @Test
    fun `planning retry reuses a non blank request id`() = runTest {
        val repository = AmbiguousFirstPlanningRepository()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(state = state, planningRepository = repository, emitMessage = {})

        actions.submitShiftPlanningRequest(2026, 2027)
        advanceUntilIdle()
        actions.submitShiftPlanningRequest(2026, 2027)
        advanceUntilIdle()

        assertEquals(2, repository.ids.size)
        assertNotEquals("", repository.ids.first())
        assertEquals(1, repository.ids.distinct().size)
        assertFalse(state.value.isSubmittingShiftPlanningRequest)
    }

    @Test
    fun `completed own preview stages the exact observed bundle`() = runTest {
        val planning = RecordingPlanningRepository()
        val inspection = ControlledPlanningInspectionRepository()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        runCurrent()
        inspection.emit(completedPreviewObservation())
        runCurrent()
        assertEquals("preview-request", state.value.shiftPlanningObservation?.id)

        actions.stageLatestShiftPlanningPreview()
        runCurrent()

        val request = planning.requests.single()
        assertEquals("bundle-2026", request.bundleId)
        assertEquals(2026, request.deliveryTargetSeasonStartYear)
        assertEquals(2027, request.marketTargetSeasonStartYear)
        assertEquals(
            ShiftPlanningRequestIntent.Stage(
                ShiftPlanningPreviewReference(
                    sourceRequestId = "preview-request",
                    bundleRevision = "bundle-revision-1",
                    bundleDigest = PLANNING_DIGEST,
                ),
            ),
            request.intent,
        )
        assertNotEquals(request.id, "preview-request")
    }

    @Test
    fun `another admins preview is neither shown nor stageable`() = runTest {
        val planning = RecordingPlanningRepository()
        val inspection = ControlledPlanningInspectionRepository()
        val state = MutableStateFlow(authorizedState())
        val actions = actions(
            state = state,
            planningRepository = planning,
            inspectionRepository = inspection,
            scope = backgroundScope,
        )
        runCurrent()
        inspection.emit(completedPreviewObservation().copy(requestedByUserId = "other-admin"))
        runCurrent()
        assertEquals(null, state.value.shiftPlanningObservation)

        actions.stageLatestShiftPlanningPreview()
        runCurrent()

        assertTrue(planning.requests.isEmpty())
    }

    @Test
    fun `cancelled swap mutation clears loading without feedback or draft loss`() = runTest {
        val requestedShift = shift("requested", memberId = "admin")
        val candidateShift = shift("candidate", memberId = "member-2", dateMillis = 2_000_000_000L)
        val draft = ShiftSwapDraft(shiftId = requestedShift.id, reason = "Cambio")
        val state = MutableStateFlow(
            authorizedState().copy(shiftsFeed = listOf(requestedShift, candidateShift), shiftSwapDraft = draft),
        )
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            swapRepository = CancellingSwapRepository,
            emitMessage = messages::add,
        )

        actions.saveShiftSwapRequest()
        advanceUntilIdle()

        assertEquals(draft, state.value.shiftSwapDraft)
        assertFalse(state.value.isSavingShiftSwapRequest)
        assertEquals(emptyList<Int>(), messages)
    }

    @Test
    fun `either response expires at the effective start even if its shift vanishes while queued`() = runTest {
        val offered = shift("offered")
        val shiftedStart = offered.dateMillis + 1_000L
        val override = calendarOverride(offered.dateMillis.toWeekKey(), DeliveryWeekday.WEDNESDAY)
            .copy(deliveryDateMillis = shiftedStart)
        val alternativeShift = shift("later", dateMillis = shiftedStart + 7 * 24 * 60 * 60 * 1_000L)
        val candidate = ShiftSwapCandidate("admin", offered.id)
        val alternative = candidate.copy(shiftId = alternativeShift.id)
        val request = swapRequest().copy(requesterUserId = "requester", candidates = listOf(candidate, alternative))
        val board = listOf(offered, alternativeShift)

        for (status in listOf(ShiftSwapResponseStatus.AVAILABLE, ShiftSwapResponseStatus.UNAVAILABLE)) {
            val initial = authorizedState().copy(
                shiftSwapRequests = listOf(request),
                shiftsFeed = board,
                deliveryCalendarOverrides = listOf(override),
            )
            val state = MutableStateFlow(initial.copy(nowOverrideMillis = shiftedStart))
            val recorded = request.copy(responses = listOf(ShiftSwapResponse(
                alternative.userId, alternative.shiftId, status, shiftedStart,
            )))
            val repository = ControlledSwapResponseRepository(recorded)
            var wallClock = shiftedStart - 1L
            val actions = actions(
                state = state,
                shiftRepository = StaticShiftRepository(board),
                swapRepository = repository,
                nowMillisProvider = { wallClock },
                emitMessage = { error("Local expiry must not report a response failure") },
            )
            fun respond(shiftId: String) {
                if (status == ShiftSwapResponseStatus.AVAILABLE) {
                    actions.acceptShiftSwapRequest(request.id, shiftId)
                } else {
                    actions.rejectShiftSwapRequest(request.id, shiftId)
                }
            }

            respond(offered.id)
            assertNull(state.value.sendingShiftSwapResponse)
            advanceUntilIdle()
            assertEquals(initial.copy(nowOverrideMillis = shiftedStart), state.value)
            assertTrue(repository.commands.isEmpty())

            state.value = initial
            respond(offered.id)
            assertEquals(ShiftSwapResponseInFlight(request.id, candidate, status), state.value.sendingShiftSwapResponse)
            val partialBoard = listOf(alternativeShift)
            state.value = state.value.copy(shiftsFeed = partialBoard)
            wallClock = shiftedStart
            advanceUntilIdle()

            assertEquals(initial.copy(shiftsFeed = partialBoard), state.value)
            assertTrue(repository.commands.isEmpty())
            assertEquals(0, repository.readCalls)

            respond(alternativeShift.id)
            runCurrent()
            assertEquals(listOf(Triple(request.id, alternativeShift.id, status)), repository.commands)
            repository.responseResult.complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf(recorded), state.value.shiftSwapRequests)
            assertEquals(1, repository.readCalls)
        }
    }

    @Test
    fun `the original effective start expires both responses at tap and queued dispatch for that request only`() = runTest {
        val original = shift("requested", memberId = "requester")
        val start = original.dateMillis + 1_000L
        val override = calendarOverride(original.dateMillis.toWeekKey(), DeliveryWeekday.WEDNESDAY)
            .copy(deliveryDateMillis = start)
        val offered = shift("offered", dateMillis = start + 7 * 24 * 60 * 60 * 1_000L)
        val later = offered.copy(id = "later", dateMillis = offered.dateMillis + 7 * 24 * 60 * 60 * 1_000L)
        val candidate = ShiftSwapCandidate("admin", offered.id)
        val alternative = candidate.copy(shiftId = later.id)
        val unaffected = original.copy(id = "unaffected", dateMillis = later.dateMillis, assignedUserIds = listOf("other"))
        val request = swapRequest().copy(
            requestedShiftId = original.id, requesterUserId = "requester", candidates = listOf(candidate, alternative),
        )
        val other = request.copy(id = "other-request", requestedShiftId = unaffected.id, requesterUserId = "other")
        val board = listOf(original, offered, later, unaffected)

        for (status in listOf(ShiftSwapResponseStatus.AVAILABLE, ShiftSwapResponseStatus.UNAVAILABLE)) {
            val initial = authorizedState().copy(
                shiftSwapRequests = listOf(request, other),
                shiftsFeed = board,
                deliveryCalendarOverrides = listOf(override),
                pendingShiftSwapAvailabilityChecks = setOf(ShiftSwapAvailabilityCheck("prior-request", candidate, status)),
            )
            val stateAtStart = initial.copy(nowOverrideMillis = start)
            val state = MutableStateFlow(stateAtStart)
            val reflected = other.copy(responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, status, start)))
            val repository = ControlledSwapResponseRepository(reflected)
            repository.readback = { listOf(request, reflected) }
            var wallClock = start - 1L
            val actions = actions(
                state = state,
                shiftRepository = StaticShiftRepository(board),
                swapRepository = repository,
                nowMillisProvider = { wallClock },
                emitMessage = { error("Local expiry must not report a response failure") },
            )
            fun respond(requestId: String, shiftId: String) {
                if (status == ShiftSwapResponseStatus.AVAILABLE) {
                    actions.acceptShiftSwapRequest(requestId, shiftId)
                } else {
                    actions.rejectShiftSwapRequest(requestId, shiftId)
                }
            }

            respond(request.id, offered.id)
            respond(request.id, later.id)
            advanceUntilIdle()
            assertEquals(stateAtStart, state.value)
            assertTrue(repository.commands.isEmpty())

            state.value = initial
            respond(request.id, offered.id)
            assertEquals(ShiftSwapResponseInFlight(request.id, candidate, status), state.value.sendingShiftSwapResponse)
            val partialBoard = board - original
            state.value = state.value.copy(shiftsFeed = partialBoard)
            wallClock = start
            advanceUntilIdle()

            assertEquals(initial.copy(shiftsFeed = partialBoard), state.value)
            assertTrue(repository.commands.isEmpty())
            assertEquals(0, repository.readCalls)

            respond(other.id, offered.id)
            runCurrent()
            assertEquals(listOf(Triple(other.id, offered.id, status)), repository.commands)
            repository.responseResult.complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf(request, reflected), state.value.shiftSwapRequests)
            assertEquals(1, repository.readCalls)
        }
    }

    @Test
    fun `either response stays in flight through a same-session refresh until acknowledgement`() = runTest {
        val candidate = ShiftSwapCandidate("admin", "candidate")
        val request = swapRequest().copy(
            requesterUserId = "requester",
            candidates = listOf(candidate),
        )
        for (status in listOf(ShiftSwapResponseStatus.AVAILABLE, ShiftSwapResponseStatus.UNAVAILABLE)) {
            val reflected = request.copy(
                responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, status, 2L)),
            )
            val state = MutableStateFlow(
                authorizedState().copy(sessionEnvironment = "develop", shiftSwapRequests = listOf(request)),
            )
            val repository = ControlledSwapResponseRepository(reflected)
            val actions = actions(state = state, swapRepository = repository)
            var acknowledgements = 0

            if (status == ShiftSwapResponseStatus.AVAILABLE) {
                actions.acceptShiftSwapRequest(request.id, candidate.shiftId) {
                    assertEquals(setOf(request.id), state.value.acknowledgedShiftSwapRequestIds)
                    assertNull(state.value.sendingShiftSwapResponse)
                    assertEquals(0, repository.readCalls)
                    acknowledgements++
                }
            } else {
                actions.rejectShiftSwapRequest(request.id, candidate.shiftId)
            }
            runCurrent()
            val mode = state.value.mode as SessionMode.Authorized
            val unchangedAccess = resolveAuthorizedSessionAccessTransition(
                currentMode = mode, currentEnvironment = "develop", principal = mode.principal,
                member = mode.member, resolvedEnvironment = "develop",
            )
            state.value = state.value.reconcileAuthorizedShiftState(unchangedAccess)
            assertTrue(state.value.isUpdatingShiftSwapRequest)
            assertNull(state.value.cancellingShiftSwapRequestId)
            assertEquals(ShiftSwapResponseInFlight(request.id, candidate, status), state.value.sendingShiftSwapResponse)
            actions.acceptShiftSwapRequest(request.id, candidate.shiftId)
            actions.rejectShiftSwapRequest(request.id, candidate.shiftId)
            runCurrent()
            assertEquals(listOf(Triple(request.id, candidate.shiftId, status)), repository.commands)
            assertEquals(0, repository.readCalls)
            assertEquals(0, acknowledgements)

            repository.responseResult.complete(Unit)
            advanceUntilIdle()

            assertEquals(listOf(Triple(request.id, candidate.shiftId, status)), repository.commands)
            assertEquals(if (status == ShiftSwapResponseStatus.AVAILABLE) 1 else 0, acknowledgements)
            assertEquals(1, repository.readCalls)
            assertEquals(listOf(reflected), state.value.shiftSwapRequests)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertNull(state.value.sendingShiftSwapResponse)
            assertFalse(state.value.isUpdatingShiftSwapRequest)
        }
    }

    @Test
    fun `failed or stale availability does not report an acknowledgement`() = runTest {
        val request = swapRequest().copy(
            requesterUserId = "requester",
            candidates = listOf(ShiftSwapCandidate("admin", "candidate")),
        )
        val failures = listOf(
            RepositoryErrorKind.UNKNOWN to false,
            RepositoryErrorKind.PERMISSION_DENIED to false,
            RepositoryErrorKind.UNAVAILABLE to true,
            null to true,
        )
        for ((failure, signsOut) in failures) {
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
            val repository = ControlledSwapResponseRepository(request)
            val messages = mutableListOf<Int>()
            val actions = actions(state = state, swapRepository = repository, emitMessage = messages::add)
            var acknowledgements = 0

            actions.acceptShiftSwapRequest(
                request.id,
                "candidate",
                onResponseRejected = { error("Only the typed rejection can open the closed request dialog") },
                onUnconfirmed = { error("A definitive or stale result cannot open the uncertain response dialog") },
            ) { acknowledgements++ }
            runCurrent()
            if (signsOut) state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
            if (failure == null) {
                repository.responseResult.complete(Unit)
            } else {
                repository.responseResult.completeExceptionally(RepositoryException(failure, "respond"))
            }
            advanceUntilIdle()

            assertEquals(1, repository.commands.size)
            assertEquals(0, acknowledgements)
            assertEquals(0, repository.readCalls)
            assertEquals(if (signsOut) emptyList() else listOf(R.string.feedback_shift_swap_update_failed), messages)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.pendingShiftSwapAvailabilityChecks.isEmpty())
            assertFalse(state.value.isUpdatingShiftSwapRequest)
            assertNull(state.value.sendingShiftSwapResponse)
        }
    }

    @Test
    fun `uncertain availability does one automatic read and blocks stale responses until exactly reconciled`() = runTest {
        val candidate = ShiftSwapCandidate("admin", "candidate")
        val request = swapRequest().copy(requesterUserId = "requester", candidates = listOf(candidate))
        val availabilityCheck = ShiftSwapAvailabilityCheck(request.id, candidate, ShiftSwapResponseStatus.AVAILABLE)
        val recorded = ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L)
        for (errorKind in listOf(RepositoryErrorKind.UNAVAILABLE, RepositoryErrorKind.INVALID_DATA)) {
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
            val repository = ControlledSwapResponseRepository(request)
            repository.readback = { throw IOException("Readback is unavailable") }
            val messages = mutableListOf<Int>()
            val notices = mutableListOf<ShiftSwapAvailabilityCheck>()
            val actions = actions(
                state = state,
                swapRepository = repository,
                emitMessage = messages::add,
                automaticLoadRetryDelayMillis = 1,
            )

            actions.acceptShiftSwapRequest(request.id, candidate.shiftId, onUnconfirmed = { notices += it }) {
                error("No acknowledgement was received")
            }
            runCurrent()
            repository.responseResult.completeExceptionally(RepositoryException(errorKind, "respond"))
            advanceUntilIdle()

            assertEquals(listOf(availabilityCheck), notices)
            assertEquals(setOf(availabilityCheck), state.value.pendingShiftSwapAvailabilityChecks)
            assertEquals(1, repository.readCalls)
            assertTrue(messages.isEmpty())
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertFalse(state.value.isUpdatingShiftSwapRequest)
            assertNull(state.value.sendingShiftSwapResponse)
            assertFalse(state.value.isLoadingShifts)

            val nonMatchingSnapshots = listOf(
                emptyList(),
                listOf(request.copy(id = "other", responses = listOf(recorded))),
                listOf(request.copy(responses = listOf(recorded.copy(userId = "other")))),
                listOf(request.copy(responses = listOf(recorded.copy(shiftId = "other")))),
            )
            for (snapshot in nonMatchingSnapshots) {
                repository.readback = { snapshot }
                actions.refreshShiftBoard(reuseInFlightRead = true, retryOnFailure = false)
                advanceUntilIdle()
                assertEquals(setOf(availabilityCheck), state.value.pendingShiftSwapAvailabilityChecks)
                assertTrue(snapshot.none(availabilityCheck::isConfirmedBy))
            }
            actions.acceptShiftSwapRequest(request.id, candidate.shiftId)
            actions.rejectShiftSwapRequest(request.id, candidate.shiftId)
            advanceUntilIdle()
            assertEquals(1, repository.commands.size)

            val reflected = request.copy(responses = listOf(recorded))
            repository.readback = { listOf(reflected) }
            actions.refreshShiftBoard(reuseInFlightRead = true, retryOnFailure = false)
            advanceUntilIdle()
            actions.acceptShiftSwapRequest(request.id, candidate.shiftId)
            advanceUntilIdle()
            assertEquals(listOf(reflected), state.value.shiftSwapRequests)
            assertEquals(6, repository.readCalls)
            assertTrue(availabilityCheck.isConfirmedBy(reflected))
            assertTrue(state.value.pendingShiftSwapAvailabilityChecks.isEmpty())
            assertEquals(1, repository.commands.size)
            assertTrue(messages.isEmpty())
        }
    }

    @Test
    fun `availability readback after an unknown outcome replaces an earlier board read`() = runTest {
        val candidate = ShiftSwapCandidate("admin", "candidate")
        val request = swapRequest().copy(requesterUserId = "requester", candidates = listOf(candidate))
        val availability = ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L)
        val terminal = request.copy(status = ShiftSwapRequestStatus.CANCELLED, responses = listOf(availability))
        val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
        val repository = ControlledSwapResponseRepository(request)
        val previous = CompletableDeferred<List<ShiftSwapRequest>>()
        repository.readback = { if (repository.readCalls == 1) previous.await() else listOf(terminal) }
        val actions = actions(state = state, swapRepository = repository)
        val notices = mutableListOf<ShiftSwapAvailabilityCheck>()

        actions.refreshShiftBoard()
        runCurrent()
        assertEquals(1, repository.readCalls)
        actions.acceptShiftSwapRequest(request.id, candidate.shiftId, onUnconfirmed = { notices += it })
        runCurrent()
        repository.responseResult.completeExceptionally(RepositoryException(RepositoryErrorKind.UNAVAILABLE, "respond"))
        runCurrent()

        assertEquals(2, repository.readCalls)
        assertEquals(listOf(terminal), state.value.shiftSwapRequests)
        assertTrue(state.value.pendingShiftSwapAvailabilityChecks.isEmpty())
        assertFalse(notices.single().isConfirmedBy(terminal))
        previous.complete(listOf(request))
        advanceUntilIdle()
        assertEquals(listOf(terminal), state.value.shiftSwapRequests)
        assertEquals(1, repository.commands.size)
    }

    @Test
    fun `uncertain decline refreshes once and keeps both responses blocked until the recorded decline is read`() = runTest {
        val candidate = ShiftSwapCandidate("admin", "candidate")
        val request = swapRequest().copy(requesterUserId = "requester", candidates = listOf(candidate))
        val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
        val repository = ControlledSwapResponseRepository(request)
        repository.readback = { throw IOException("Readback is unavailable") }
        val messages = mutableListOf<Int>()
        val notices = mutableListOf<ShiftSwapAvailabilityCheck>()
        val actions = actions(
            state = state,
            swapRepository = repository,
            emitMessage = messages::add,
            automaticLoadRetryDelayMillis = 1,
        )

        actions.rejectShiftSwapRequest(request.id, candidate.shiftId, onUnconfirmed = notices::add)
        runCurrent()
        repository.responseResult.completeExceptionally(RepositoryException(RepositoryErrorKind.UNAVAILABLE, "respond"))
        advanceUntilIdle()

        val expectedCommand = Triple(request.id, candidate.shiftId, ShiftSwapResponseStatus.UNAVAILABLE)
        assertEquals(listOf(expectedCommand), repository.commands)
        assertEquals(1, repository.readCalls)
        val pending = state.value.pendingShiftSwapAvailabilityChecks.single()
        assertEquals(listOf(pending), notices)
        assertEquals(request.id, pending.requestId)
        assertEquals(candidate, pending.candidate)
        assertEquals(ShiftSwapResponseStatus.UNAVAILABLE, pending.expectedStatus)
        assertNull(state.value.sendingShiftSwapResponse)
        assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())
        assertTrue(messages.isEmpty())

        repository.readback = { listOf(request) }
        actions.refreshShiftBoard(reuseInFlightRead = true, retryOnFailure = false)
        advanceUntilIdle()
        assertEquals(setOf(pending), state.value.pendingShiftSwapAvailabilityChecks)
        actions.acceptShiftSwapRequest(request.id, candidate.shiftId)
        actions.rejectShiftSwapRequest(request.id, candidate.shiftId)
        advanceUntilIdle()
        assertEquals(listOf(expectedCommand), repository.commands)

        val response = ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.UNAVAILABLE, 2L)
        val reflected = request.copy(responses = listOf(response))
        val opposite = request.copy(responses = listOf(response.copy(status = ShiftSwapResponseStatus.AVAILABLE)))
        assertFalse(pending.isConfirmedBy(opposite))
        assertTrue(pending.isResolvedBy(opposite))
        assertFalse(pending.isConfirmedBy(reflected.copy(status = ShiftSwapRequestStatus.CANCELLED)))
        assertTrue(pending.isConfirmedBy(reflected))
        repository.readback = { listOf(reflected) }
        actions.refreshShiftBoard(reuseInFlightRead = true, retryOnFailure = false)
        advanceUntilIdle()

        assertEquals(3, repository.readCalls)
        assertEquals(listOf(reflected), state.value.shiftSwapRequests)
        assertEquals(listOf(expectedCommand), repository.commands)
        assertTrue(state.value.pendingShiftSwapAvailabilityChecks.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `closed swap responses report only to the current session without acknowledging or refreshing`() = runTest {
        val request = swapRequest().copy(
            requesterUserId = "requester",
            candidates = listOf(ShiftSwapCandidate("admin", "candidate")),
        )
        val responses = listOf(
            ShiftSwapResponseStatus.AVAILABLE to false,
            ShiftSwapResponseStatus.UNAVAILABLE to false,
            ShiftSwapResponseStatus.AVAILABLE to true,
        )
        for ((response, signsOut) in responses) {
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
            val repository = ControlledSwapResponseRepository(request)
            val messages = mutableListOf<Int>()
            val actions = actions(state = state, swapRepository = repository, emitMessage = messages::add)
            var acknowledgements = 0
            var closedNotices = 0
            val onClosed: (ShiftSwapResponseRejection) -> Unit = { reason ->
                assertEquals(ShiftSwapResponseRejection.REQUEST_CLOSED, reason)
                closedNotices++
            }
            if (response == ShiftSwapResponseStatus.AVAILABLE) {
                actions.acceptShiftSwapRequest(request.id, "candidate", onResponseRejected = onClosed) { acknowledgements++ }
            } else {
                actions.rejectShiftSwapRequest(request.id, "candidate", onResponseRejected = onClosed)
            }
            runCurrent()
            if (signsOut) state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
            repository.responseResult.completeExceptionally(
                ShiftSwapResponseRejected(ShiftSwapResponseRejection.REQUEST_CLOSED, IOException("rejected")),
            )
            advanceUntilIdle()

            assertEquals(listOf(Triple(request.id, "candidate", response)), repository.commands)
            assertEquals(if (signsOut) 0 else 1, closedNotices)
            assertEquals(0, acknowledgements)
            assertEquals(0, repository.readCalls)
            assertTrue(messages.isEmpty())
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertFalse(state.value.isUpdatingShiftSwapRequest)
            assertEquals(if (signsOut) emptyList() else listOf(request), state.value.shiftSwapRequests)
        }
    }

    @Test
    fun `an ineligible response is blocked before one read and survives failed and stale snapshots`() = runTest {
        val candidate = ShiftSwapCandidate("admin", "candidate")
        val alternative = candidate.copy(shiftId = "other-shift")
        val request = swapRequest().copy(requesterUserId = "requester", candidates = listOf(candidate, alternative))
        val otherRequest = request.copy(id = "other-request")
        val requests = listOf(request, otherRequest)
        val board = listOf(shift(candidate.shiftId), shift(alternative.shiftId))
        val target = ShiftSwapTarget.Offer(request.id, candidate)

        for (status in ShiftSwapResponseStatus.entries) {
            val state = MutableStateFlow(
                authorizedState().copy(sessionEnvironment = "develop", shiftsFeed = board, shiftSwapRequests = requests),
            )
            val repository = ControlledSwapResponseRepository(request)
            val read = CompletableDeferred<List<ShiftSwapRequest>>()
            repository.readback = { read.await() }
            val notices = mutableListOf<ShiftSwapResponseRejection>()
            val messages = mutableListOf<Int>()
            val actions = actions(
                state = state,
                shiftRepository = StaticShiftRepository(board),
                swapRepository = repository,
                emitMessage = messages::add,
                automaticLoadRetryDelayMillis = 1L,
            )
            val onRejected: (ShiftSwapResponseRejection) -> Unit = { reason ->
                assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
                assertEquals(0, repository.readCalls)
                notices += reason
            }
            when (status) {
                ShiftSwapResponseStatus.AVAILABLE ->
                    actions.acceptShiftSwapRequest(request.id, candidate.shiftId, onResponseRejected = onRejected)
                ShiftSwapResponseStatus.UNAVAILABLE ->
                    actions.rejectShiftSwapRequest(request.id, candidate.shiftId, onResponseRejected = onRejected)
            }
            runCurrent()
            repository.responseResult.completeExceptionally(
                ShiftSwapResponseRejected(ShiftSwapResponseRejection.SHIFT_UNAVAILABLE, IOException("reassigned")),
            )
            runCurrent()
            assertTrue(state.value.isLoadingShifts)
            assertFalse(state.value.isUpdatingShiftSwapRequest)
            assertEquals(listOf(ShiftSwapResponseRejection.SHIFT_UNAVAILABLE), notices)
            assertEquals(1, repository.readCalls)

            fun tryBothResponses() {
                actions.acceptShiftSwapRequest(request.id, candidate.shiftId)
                actions.rejectShiftSwapRequest(request.id, candidate.shiftId)
            }
            val command = Triple(request.id, candidate.shiftId, status)
            tryBothResponses()
            read.completeExceptionally(IOException("read failed"))
            advanceUntilIdle()
            assertEquals(listOf(command), repository.commands)
            assertEquals(1, repository.readCalls)
            assertTrue(state.value.hasShiftsLoadFailure)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.pendingShiftSwapAvailabilityChecks.isEmpty())

            val mode = state.value.mode as SessionMode.Authorized
            val unchangedAccess = resolveAuthorizedSessionAccessTransition(
                currentMode = mode, currentEnvironment = "develop", principal = mode.principal,
                member = mode.member, resolvedEnvironment = "develop",
            )
            state.value = state.value.reconcileAuthorizedShiftState(unchangedAccess)
            repository.readback = { requests }
            actions.refreshShiftBoard()
            advanceUntilIdle()
            tryBothResponses()
            advanceUntilIdle()
            assertEquals(2, repository.readCalls)
            assertEquals(listOf(command), repository.commands)
            assertEquals(board, state.value.shiftsFeed)
            assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
            assertTrue(messages.isEmpty())

            actions.rejectShiftSwapRequest(request.id, alternative.shiftId)
            advanceUntilIdle()
            actions.rejectShiftSwapRequest(otherRequest.id, candidate.shiftId)
            advanceUntilIdle()
            assertEquals(
                listOf(
                    command,
                    Triple(request.id, alternative.shiftId, ShiftSwapResponseStatus.UNAVAILABLE),
                    Triple(otherRequest.id, candidate.shiftId, ShiftSwapResponseStatus.UNAVAILABLE),
                ),
                repository.commands,
            )
            assertEquals(setOf(target, ShiftSwapTarget.Offer(request.id, alternative),
                ShiftSwapTarget.Offer(otherRequest.id, candidate)), state.value.ineligibleShiftSwapTargets)
            assertTrue(state.value.toSignedOutSessionState(false).ineligibleShiftSwapTargets.isEmpty())
        }
    }

    @Test
    fun `a stale availability rejection only reports to its owning application and does not reload`() = runTest {
        val candidate = ShiftSwapCandidate("other", "candidate")
        val request = swapRequest().copy(
            candidates = listOf(candidate),
            responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L)),
        )
        val stale = ShiftSwapApplyRejected(ShiftSwapApplyRejection.CANDIDATE_UNAVAILABLE, IOException("Rejection"))
        val cases = listOf(
            Triple(stale, false, 1),
            Triple(stale, true, 0),
            Triple(RepositoryException(RepositoryErrorKind.UNKNOWN, "apply"), false, 0),
        )
        for ((failure, signsOut, expectedNotices) in cases) {
            val assignment = shift("shift")
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request), shiftsFeed = listOf(assignment)))
            val result = CompletableDeferred<Unit>()
            val shiftRepository = CountingShiftRepository()
            val commands = mutableListOf<Pair<String, String>>()
            val messages = mutableListOf<Int>()
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                    commands += requestId to candidateShiftId
                    result.await()
                }
            }
            val actions = actions(state = state, shiftRepository = shiftRepository, swapRepository = repository, emitMessage = messages::add)
            var notices = 0

            actions.confirmShiftSwapRequest(request.id, candidate) { reason ->
                assertEquals(ShiftSwapApplyFeedback.CandidateUnavailable, reason)
                notices++
            }
            runCurrent()
            assertTrue(state.value.isUpdatingShiftSwapRequest)
            assertEquals(ShiftSwapApplication(request.id, candidate), state.value.confirmingShiftSwapApplication)
            if (signsOut) state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
            result.completeExceptionally(failure)
            advanceUntilIdle()

            assertEquals(listOf(request.id to candidate.shiftId), commands)
            assertEquals(expectedNotices, notices)
            assertEquals(if (!signsOut && expectedNotices == 0) listOf(R.string.feedback_shift_swap_update_failed) else emptyList(), messages)
            assertEquals(0, shiftRepository.readCount)
            assertEquals(if (signsOut) emptyList() else listOf(request), state.value.shiftSwapRequests)
            assertEquals(if (signsOut) emptyList() else listOf(assignment), state.value.shiftsFeed)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertFalse(state.value.isUpdatingShiftSwapRequest)
            assertNull(state.value.confirmingShiftSwapApplication)
        }
    }

    @Test
    fun `assignment conflict removes the exact apply target before refreshing and protects against stale reads`() = runTest {
        val candidate = ShiftSwapCandidate("candidate-user", "candidate-shift")
        val alternative = ShiftSwapCandidate("alternative-user", "alternative-shift")
        val candidates = listOf(candidate, alternative)
        val request = swapRequest().copy(
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L) },
        )
        val otherRequest = request.copy(id = "other-request")
        val requests = listOf(request, otherRequest)
        val board = listOf(
            shift(request.requestedShiftId, memberId = "other").copy(helperUserId = "admin"),
            shift(candidate.shiftId, memberId = "other", dateMillis = java.time.Duration.ofDays(15).toMillis())
                .copy(helperUserId = candidate.userId),
            shift(alternative.shiftId, memberId = alternative.userId, dateMillis = java.time.Duration.ofDays(15).toMillis()),
        )
        val target = ShiftSwapTarget.Offer(request.id, candidate)
        val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = requests, shiftsFeed = board))
        val reply = CompletableDeferred<Unit>()
        val failedRead = CompletableDeferred<List<ShiftSwapRequest>>()
        var readback: suspend () -> List<ShiftSwapRequest> = { failedRead.await() }
        var reads = 0
        val commands = mutableListOf<Pair<String, String>>()
        val notices = mutableListOf<ShiftSwapApplyFeedback>()
        val messages = mutableListOf<Int>()
        val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
            override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                commands += requestId to candidateShiftId
                reply.await()
            }

            override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                reads++
                return readback()
            }
        }
        val actions = actions(
            state = state,
            shiftRepository = StaticShiftRepository(board),
            swapRepository = repository,
            automaticLoadRetryDelayMillis = 1L,
            emitMessage = messages::add,
        )

        val withdrawn = request.copy(responses = request.responses.map { response ->
            if (response.userId == candidate.userId) response.copy(status = ShiftSwapResponseStatus.UNAVAILABLE) else response
        })
        state.value = state.value.copy(shiftSwapRequests = listOf(withdrawn, otherRequest))
        actions.confirmShiftSwapRequest(request.id, candidate)
        runCurrent()
        assertTrue(commands.isEmpty())

        // Known missing requester or candidate assignment also blocks a stale UI callback.
        state.value = state.value.copy(shiftSwapRequests = requests)
        for (invalidShift in board.take(2)) {
            state.value = state.value.copy(
                shiftsFeed = board.map { if (it.id == invalidShift.id) it.copy(helperUserId = null) else it },
            )
            actions.confirmShiftSwapRequest(request.id, candidate)
            runCurrent()
            assertTrue(commands.isEmpty())
        }
        state.value = state.value.copy(shiftsFeed = board)
        actions.confirmShiftSwapRequest(request.id, candidate) { reason ->
            assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
            assertEquals(0, reads)
            notices += reason
        }
        runCurrent()
        reply.completeExceptionally(ShiftSwapApplyRejected(ShiftSwapApplyRejection.SHIFT_UNAVAILABLE, IOException("reassigned")))
        runCurrent()

        assertEquals(listOf(ShiftSwapApplyFeedback.ShiftUnavailable), notices)
        assertTrue(state.value.isLoadingShifts)
        assertEquals(1, reads)
        actions.confirmShiftSwapRequest(request.id, candidate)
        failedRead.completeExceptionally(IOException("read failed"))
        advanceUntilIdle()
        assertTrue(state.value.hasShiftsLoadFailure)
        assertEquals(1, reads)
        assertEquals(listOf(request.id to candidate.shiftId), commands)

        readback = { requests }
        actions.refreshShiftBoard()
        advanceUntilIdle()
        actions.confirmShiftSwapRequest(request.id, candidate)
        advanceUntilIdle()
        assertEquals(2, reads)
        assertEquals(listOf(request.id to candidate.shiftId), commands)
        assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
        assertEquals(requests, state.value.shiftSwapRequests)
        assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
        assertTrue(state.value.pendingShiftSwapApplicationChecks.isEmpty())

        actions.confirmShiftSwapRequest(request.id, alternative)
        advanceUntilIdle()
        actions.confirmShiftSwapRequest(otherRequest.id, candidate)
        advanceUntilIdle()
        assertEquals(
            listOf(request.id to candidate.shiftId, request.id to alternative.shiftId, otherRequest.id to candidate.shiftId),
            commands,
        )
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `inactive participant removes every offer of that member on that request across stale or failed reads`() = runTest {
        val selected = ShiftSwapCandidate("ana", "first")
        val alternate = selected.copy(shiftId = "second")
        val previouslyUnseen = selected.copy(shiftId = "previously-unseen")
        val anotherMember = ShiftSwapCandidate("paula", "third")
        val candidates = listOf(selected, alternate, anotherMember)
        val request = swapRequest().copy(
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L) },
        )
        val otherRequest = request.copy(id = "other-request")
        val olderSnapshot = request.copy(
            candidates = request.candidates + previouslyUnseen,
            responses = request.responses + ShiftSwapResponse(selected.userId, previouslyUnseen.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L),
        )
        val initialRequests = listOf(request, otherRequest)
        val target = ShiftSwapTarget.MemberOnRequest(request.id, selected.userId)
        for (inView in listOf(false, true)) {
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = initialRequests))
            val read = CompletableDeferred<List<ShiftSwapRequest>>()
            var readback: suspend () -> List<ShiftSwapRequest> = { read.await() }
            val commands = mutableListOf<Pair<String, String>>()
            val notices = mutableListOf<ShiftSwapApplyFeedback>()
            val messages = mutableListOf<Int>()
            var reads = 0
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                    commands += requestId to candidateShiftId
                    throw ShiftSwapApplyRejected(ShiftSwapApplyRejection.PARTICIPANT_INACTIVE, IOException("inactive"))
                }

                override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                    reads++
                    return readback()
                }
            }
            val actions = actions(
                state = state,
                swapRepository = repository,
                automaticLoadRetryDelayMillis = 1L,
                emitMessage = messages::add,
            )
            val feedback: ((ShiftSwapApplyFeedback) -> Unit)? = if (inView) {
                { notice ->
                    assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
                    assertEquals(0, reads)
                    notices += notice
                }
            } else null
            actions.confirmShiftSwapRequest(request.id, selected, onApplyFeedback = feedback)
            runCurrent()

            assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
            assertEquals(if (inView) listOf(ShiftSwapApplyFeedback.ParticipantUnavailable) else emptyList(), notices)
            assertTrue(state.value.isLoadingShifts)
            assertEquals(1, reads)
            actions.confirmShiftSwapRequest(request.id, alternate)
            read.completeExceptionally(IOException("read failed"))
            advanceUntilIdle()
            assertTrue(state.value.hasShiftsLoadFailure)
            assertEquals(1, reads)
            assertEquals(listOf(request.id to selected.shiftId), commands)

            readback = { listOf(olderSnapshot, otherRequest) }
            actions.refreshShiftBoard()
            advanceUntilIdle()
            actions.confirmShiftSwapRequest(request.id, selected)
            actions.confirmShiftSwapRequest(request.id, alternate)
            actions.confirmShiftSwapRequest(request.id, previouslyUnseen)
            advanceUntilIdle()
            assertEquals(2, reads)
            assertEquals(listOf(request.id to selected.shiftId), commands)
            assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
            assertEquals(listOf(olderSnapshot, otherRequest), state.value.shiftSwapRequests)
            assertTrue(state.value.closedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.pendingShiftSwapApplicationChecks.isEmpty())

            actions.confirmShiftSwapRequest(request.id, anotherMember)
            advanceUntilIdle()
            actions.confirmShiftSwapRequest(otherRequest.id, selected)
            advanceUntilIdle()
            assertEquals(
                listOf(request.id to selected.shiftId, request.id to anotherMember.shiftId, otherRequest.id to selected.shiftId),
                commands,
            )
            assertTrue(messages.isEmpty())
            assertTrue(state.value.toSignedOutSessionState(false).ineligibleShiftSwapTargets.isEmpty())
        }
    }

    @Test
    fun `expired offer fences the candidate and reads once whether detected locally or by apply`() = runTest {
        val candidate = ShiftSwapCandidate("candidate", "candidate-shift")
        val request = swapRequest().copy(
            candidates = listOf(candidate),
            responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L)),
        )
        val target = ShiftSwapTarget.Offer(request.id, candidate)
        val cases = listOf(
            ShiftType.DELIVERY to true,
            ShiftType.DELIVERY to false,
            ShiftType.MARKET to true,
            ShiftType.MARKET to false,
            null to false,
        )
        for ((type, localExpiration) in cases) {
            val now = 5_000L
            val elapsed = if (type == ShiftType.DELIVERY) java.time.Duration.ofDays(14).toMillis() else 0L
            val offeredAt = now + elapsed - if (localExpiration) 1L else 0L
            val board = type?.let {
                listOf(
                    shift(request.requestedShiftId, dateMillis = now + 1_000L, type = it),
                    shift(candidate.shiftId, memberId = candidate.userId, dateMillis = offeredAt, type = it),
                )
            }.orEmpty()
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request), shiftsFeed = board))
            val read = CompletableDeferred<List<ShiftSwapRequest>>()
            val commands = mutableListOf<Pair<String, String>>()
            val notices = mutableListOf<ShiftSwapApplyFeedback>()
            val messages = mutableListOf<Int>()
            var reads = 0
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                    commands += requestId to candidateShiftId
                    throw ShiftSwapApplyRejected(ShiftSwapApplyRejection.CANDIDATE_EXPIRED, IOException("deadline"))
                }

                override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                    reads++
                    return read.await()
                }
            }
            val actions = actions(
                state = state,
                shiftRepository = StaticShiftRepository(board),
                swapRepository = repository,
                automaticLoadRetryDelayMillis = 1L,
                emitMessage = messages::add,
                nowMillisProvider = { now },
            )
            actions.confirmShiftSwapRequest(request.id, candidate) { notice ->
                assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
                assertEquals(0, reads)
                notices += notice
            }
            runCurrent()

            assertEquals(listOf(ShiftSwapApplyFeedback.CandidateExpired(type)), notices)
            assertEquals(1, reads)
            assertTrue(state.value.isLoadingShifts)
            actions.confirmShiftSwapRequest(request.id, candidate)
            read.complete(listOf(request))
            advanceUntilIdle()
            actions.confirmShiftSwapRequest(request.id, candidate)
            advanceUntilIdle()

            assertEquals(if (localExpiration) emptyList() else listOf(request.id to candidate.shiftId), commands)
            assertEquals(1, reads)
            assertEquals(setOf(target), state.value.ineligibleShiftSwapTargets)
            assertEquals(listOf(request), state.value.shiftSwapRequests)
            assertEquals(board, state.value.shiftsFeed)
            assertTrue(state.value.closedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.pendingShiftSwapApplicationChecks.isEmpty())
            assertTrue(messages.isEmpty())
        }
    }

    @Test
    fun `the original effective start blocks confirmation at tap and queued dispatch without a receipt or read`() = runTest {
        val start = 5_000L
        val candidate = ShiftSwapCandidate("ana", "offered")
        val request = swapRequest().copy(
            candidates = listOf(candidate),
            responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L)),
        )
        for (type in ShiftType.entries) {
            val storedDate = if (type == ShiftType.DELIVERY) start + 1_000L else start
            val requested = shift(request.requestedShiftId, dateMillis = storedDate, type = type)
            val offered = shift(candidate.shiftId, candidate.userId, dateMillis = start + 2_000_000_000L, type = type)
            val overrides = if (type == ShiftType.DELIVERY) {
                listOf(calendarOverride(storedDate.toWeekKey(), DeliveryWeekday.WEDNESDAY).copy(deliveryDateMillis = start))
            } else emptyList()
            val initial = authorizedState().copy(
                shiftsFeed = listOf(requested, offered),
                shiftSwapRequests = listOf(request),
                deliveryCalendarOverrides = overrides,
                pendingShiftSwapApplicationChecks = setOf("earlier-unconfirmed-request"),
            )
            val stateAtStart = initial.copy(nowOverrideMillis = start)
            val state = MutableStateFlow(stateAtStart)
            val notices = mutableListOf<ShiftSwapApplyFeedback>()
            var wallClock = start - 1L
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                    error("An expired original shift must never be submitted")
                }

                override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> =
                    error("The effective deadline does not require a read")
            }
            val actions = actions(
                state = state,
                swapRepository = repository,
                nowMillisProvider = { wallClock },
                emitMessage = { error("A local expiry must not report a send or read failure") },
            )
            fun confirm() = actions.confirmShiftSwapRequest(
                request.id, candidate,
                onUnconfirmed = { error("No request was sent") },
                onApplyFeedback = notices::add,
            )

            confirm()
            advanceUntilIdle()
            assertEquals(stateAtStart, state.value)
            assertEquals(listOf(ShiftSwapApplyFeedback.RequestedShiftPassed), notices)

            state.value = initial
            confirm()
            assertEquals(ShiftSwapApplication(request.id, candidate), state.value.confirmingShiftSwapApplication)
            assertTrue(state.value.isUpdatingShiftSwapRequest)
            val partialBoard = listOf(offered)
            state.value = state.value.copy(shiftsFeed = partialBoard)
            wallClock = start
            advanceUntilIdle()

            assertEquals(initial.copy(shiftsFeed = partialBoard), state.value)
            assertEquals(List(2) { ShiftSwapApplyFeedback.RequestedShiftPassed }, notices)
        }
    }

    @Test
    fun `a passed requested shift fences every apply without blocking cancellation`() = runTest {
        val now = 5_000L
        val candidates = listOf(ShiftSwapCandidate("ana", "offered"), ShiftSwapCandidate("paula", "alternative"))
        val request = swapRequest().copy(
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L) },
        )
        val marker = ShiftSwapTarget.PassedRequestedShift(request.id)
        for (requestedDate in listOf(now - 1L, null)) {
            val requested = requestedDate?.let { shift(request.requestedShiftId, dateMillis = it) }
            val offered = candidates.map { shift(it.shiftId, it.userId, dateMillis = now + 2_000_000_000L) }
            val board = listOfNotNull(requested) + offered
            val overrides = requested?.let {
                calendarOverride(it.dateMillis.toWeekKey(), DeliveryWeekday.WEDNESDAY).copy(deliveryDateMillis = now + 1L)
            }
            val state = MutableStateFlow(authorizedState().copy(
                shiftSwapRequests = listOf(request), shiftsFeed = board, deliveryCalendarOverrides = listOfNotNull(overrides),
            ))
            val read = CompletableDeferred<List<ShiftSwapRequest>>()
            val attempts = mutableListOf<String>()
            val cancelled = mutableListOf<String>()
            val notices = mutableListOf<ShiftSwapApplyFeedback>()
            val messages = mutableListOf<Int>()
            var reads = 0
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                    attempts += candidateShiftId
                    throw ShiftSwapApplyRejected(ShiftSwapApplyRejection.REQUESTED_SHIFT_PASSED, IOException("past shift"))
                }

                override suspend fun cancelShiftSwapRequest(requestId: String) {
                    cancelled += requestId
                }

                override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                    reads++
                    return if (reads == 1) read.await() else listOf(request.copy(status = ShiftSwapRequestStatus.CANCELLED))
                }
            }
            val actions = actions(
                state = state,
                shiftRepository = StaticShiftRepository(offered),
                swapRepository = repository,
                automaticLoadRetryDelayMillis = 1L,
                emitMessage = messages::add,
                nowMillisProvider = { now },
            )
            actions.confirmShiftSwapRequest(request.id, candidates.first()) { notice ->
                assertEquals(setOf(marker), state.value.ineligibleShiftSwapTargets)
                assertEquals(0, reads)
                notices += notice
            }
            runCurrent()
            assertEquals(1, reads)
            assertTrue(state.value.isLoadingShifts)
            actions.confirmShiftSwapRequest(request.id, candidates.last())
            if (requestedDate == null) read.completeExceptionally(IOException("board unavailable"))
            else read.complete(listOf(request))
            advanceUntilIdle()
            candidates.forEach { actions.confirmShiftSwapRequest(request.id, it) }
            advanceUntilIdle()

            assertEquals(listOf(ShiftSwapApplyFeedback.RequestedShiftPassed), notices)
            val expectedAttempts = if (requestedDate == now - 1L) emptyList() else listOf(candidates.first().shiftId)
            assertEquals(expectedAttempts, attempts)
            assertEquals(1, reads)
            assertEquals(setOf(marker), state.value.ineligibleShiftSwapTargets)
            assertEquals(listOf(request), state.value.shiftSwapRequests)
            assertTrue(state.value.closedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.pendingShiftSwapApplicationChecks.isEmpty())
            assertTrue(messages.isEmpty())

            actions.cancelShiftSwapRequest(request.id)
            advanceUntilIdle()
            assertEquals(listOf(request.id), cancelled)
            assertEquals(ShiftSwapRequestStatus.CANCELLED, state.value.shiftSwapRequests.single().status)
        }
    }

    @Test
    fun `closed apply or cancel fences the request and reports only its exact canonical result`() = runTest {
        val candidates = listOf(ShiftSwapCandidate("first", "shift_1"), ShiftSwapCandidate("second", "shift_2"))
        val request = swapRequest().copy(
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L) },
        )
        val cancelled = request.copy(status = ShiftSwapRequestStatus.CANCELLED)
        val applied = request.copy(status = ShiftSwapRequestStatus.APPLIED)
        val otherCancelled = cancelled.copy(id = "other-request")
        val results = listOf<Pair<Result<List<ShiftSwapRequest>>, ShiftSwapClosedRequestFeedback>>(
            Result.success(listOf(cancelled)) to ShiftSwapClosedRequestFeedback.Cancelled,
            Result.success(listOf(applied)) to ShiftSwapClosedRequestFeedback.Applied(applied),
            Result.success(listOf(request, otherCancelled)) to ShiftSwapClosedRequestFeedback.Unresolved,
            Result.success(listOf(otherCancelled)) to ShiftSwapClosedRequestFeedback.Unresolved,
            Result.failure<List<ShiftSwapRequest>>(IOException("readback unavailable")) to ShiftSwapClosedRequestFeedback.Unresolved,
        )
        val scenarios = results.flatMap { result -> listOf(false, true).map { cancelFirst -> result to cancelFirst } }
        for ((response, cancelFirst) in scenarios) {
            val (result, expected) = response
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
            val read = CompletableDeferred<List<ShiftSwapRequest>>()
            val applications = mutableListOf<Pair<String, String>>()
            val notices = mutableListOf<ShiftSwapClosedRequestFeedback>()
            val messages = mutableListOf<Int>()
            var reads = 0
            var cancellations = 0
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                    applications += requestId to candidateShiftId
                    throw ShiftSwapApplyRejected(ShiftSwapApplyRejection.REQUEST_CLOSED, IOException("closed"))
                }

                override suspend fun cancelShiftSwapRequest(requestId: String) {
                    cancellations++
                    throw ShiftSwapCancellationRejected(ShiftSwapCancellationRejection.REQUEST_CLOSED, IOException("closed"))
                }

                override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                    reads++
                    return read.await()
                }
            }
            val actions = actions(
                state = state,
                swapRepository = repository,
                automaticLoadRetryDelayMillis = 1L,
                emitMessage = messages::add,
            )
            if (cancelFirst) {
                actions.cancelShiftSwapRequest(request.id) { notices += it as ShiftSwapClosedRequestFeedback }
            } else {
                actions.confirmShiftSwapRequest(request.id, candidates.first()) { notices += it as ShiftSwapClosedRequestFeedback }
            }
            runCurrent()

            assertEquals(setOf(request.id), state.value.closedShiftSwapRequestIds)
            assertEquals(listOf(request), state.value.shiftSwapRequests)
            assertTrue(state.value.isLoadingShifts)
            assertTrue(notices.isEmpty())
            candidates.forEach { actions.confirmShiftSwapRequest(request.id, it) }
            actions.cancelShiftSwapRequest(request.id)
            assertEquals(1, reads)
            result.fold(read::complete, read::completeExceptionally)
            advanceUntilIdle()

            candidates.forEach { actions.confirmShiftSwapRequest(request.id, it) }
            actions.cancelShiftSwapRequest(request.id)
            advanceUntilIdle()
            assertFalse(state.value.isLoadingShifts)
            assertEquals(result.isFailure, state.value.hasShiftsLoadFailure)
            assertEquals(listOf(expected), notices)
            assertEquals(if (cancelFirst) emptyList() else listOf(request.id to candidates.first().shiftId), applications)
            assertEquals(if (cancelFirst) 1 else 0, cancellations)
            assertEquals(1, reads)
            assertEquals(result.getOrNull() ?: listOf(request), state.value.shiftSwapRequests)
            assertEquals(setOf(request.id), state.value.closedShiftSwapRequestIds)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.pendingShiftSwapApplicationChecks.isEmpty())
            assertTrue(messages.isEmpty())
            assertTrue(state.value.toSignedOutSessionState(false).closedShiftSwapRequestIds.isEmpty())
        }
    }

    @Test
    fun `new board owner can settle a closed cancellation but signout discards its result`() = runTest {
        val candidate = ShiftSwapCandidate("candidate", "candidate-shift")
        val request = swapRequest().copy(
            candidates = listOf(candidate),
            responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L)),
        )
        for (signsOut in listOf(false, true)) {
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
            val reads = mutableListOf<CompletableDeferred<List<ShiftSwapRequest>>>()
            val notices = mutableListOf<ShiftSwapCancellationFailure>()
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun cancelShiftSwapRequest(requestId: String) {
                    throw ShiftSwapCancellationRejected(ShiftSwapCancellationRejection.REQUEST_CLOSED, IOException("closed"))
                }

                override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                    val read = CompletableDeferred<List<ShiftSwapRequest>>()
                    reads += read
                    return read.await()
                }
            }
            val actions = actions(state = state, swapRepository = repository)
            actions.cancelShiftSwapRequest(request.id, onFailure = notices::add)
            runCurrent()
            assertEquals(1, reads.size)
            actions.refreshShiftBoard(retryOnFailure = false)
            runCurrent()
            assertEquals(2, reads.size)
            reads[0].complete(listOf(request.copy(status = ShiftSwapRequestStatus.APPLIED)))
            runCurrent()
            assertTrue(notices.isEmpty())
            if (signsOut) state.value = state.value.toSignedOutSessionState(false)
            reads[1].complete(listOf(request.copy(status = ShiftSwapRequestStatus.CANCELLED)))
            advanceUntilIdle()
            assertEquals(if (signsOut) emptyList() else listOf(ShiftSwapClosedRequestFeedback.Cancelled), notices)
        }
    }

    @Test
    fun `uncertain apply reads once automatically and locks every candidate until the same request is terminal`() = runTest {
        val firstCandidate = ShiftSwapCandidate("first", "shift_1")
        val secondCandidate = ShiftSwapCandidate("second", "shift_2")
        val candidates = listOf(firstCandidate, secondCandidate)
        val request = swapRequest().copy(
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L) },
        )
        val assignment = shift("shift")
        for (errorKind in listOf(RepositoryErrorKind.UNAVAILABLE, RepositoryErrorKind.INVALID_DATA)) {
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request), shiftsFeed = listOf(assignment)))
            val commands = mutableListOf<Pair<String, String>>()
            val result = CompletableDeferred<Unit>()
            val messages = mutableListOf<Int>()
            var reads = 0
            var readback: suspend () -> List<ShiftSwapRequest> = { throw IOException("Readback is unavailable") }
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                    commands += requestId to candidateShiftId
                    result.await()
                }

                override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                    reads++
                    return readback()
                }
            }
            val actions = actions(
                state = state,
                shiftRepository = StaticShiftRepository(listOf(assignment)),
                swapRepository = repository,
                automaticLoadRetryDelayMillis = 1,
                emitMessage = messages::add,
            )
            var unconfirmed = 0
            actions.confirmShiftSwapRequest(request.id, firstCandidate, onUnconfirmed = { unconfirmed++ })
            runCurrent()
            result.completeExceptionally(RepositoryException(errorKind, "apply"))
            advanceUntilIdle()

            assertEquals(1, unconfirmed)
            assertEquals(1, reads)
            assertEquals(setOf(request.id), state.value.pendingShiftSwapApplicationChecks)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertFalse(state.value.isUpdatingShiftSwapRequest)
            assertEquals(listOf(assignment), state.value.shiftsFeed)
            assertTrue(messages.isEmpty())

            val otherApplied = request.copy(id = "other", status = ShiftSwapRequestStatus.APPLIED)
            readback = { listOf(otherApplied, request) }
            actions.refreshShiftBoard(reuseInFlightRead = true, retryOnFailure = false)
            advanceUntilIdle()
            assertEquals(setOf(request.id), state.value.pendingShiftSwapApplicationChecks)
            actions.confirmShiftSwapRequest(request.id, firstCandidate)
            actions.confirmShiftSwapRequest(request.id, secondCandidate)
            advanceUntilIdle()
            assertEquals(listOf(request.id to firstCandidate.shiftId), commands)

            val terminal = request.copy(status = if (errorKind == RepositoryErrorKind.UNAVAILABLE) {
                ShiftSwapRequestStatus.APPLIED
            } else {
                ShiftSwapRequestStatus.CANCELLED
            })
            readback = { listOf(terminal) }
            actions.refreshShiftBoard(reuseInFlightRead = true, retryOnFailure = false)
            advanceUntilIdle()
            actions.confirmShiftSwapRequest(request.id, secondCandidate)
            advanceUntilIdle()
            assertEquals(listOf(terminal), state.value.shiftSwapRequests)
            assertTrue(state.value.pendingShiftSwapApplicationChecks.isEmpty())
            assertEquals(3, reads)
            assertEquals(listOf(request.id to firstCandidate.shiftId), commands)
            assertTrue(messages.isEmpty())
        }
    }

    @Test
    fun `only cancellation failures owned by the current session report scoped feedback without a refresh`() = runTest {
        val request = swapRequest().copy(requesterUserId = "admin")
        val definite = RepositoryException(RepositoryErrorKind.PERMISSION_DENIED, "cancel")
        val cases = listOf(
            Triple(definite, ShiftSwapCancellationFailure.Rejected, false),
            Triple(RepositoryException(RepositoryErrorKind.INVALID_DATA, "cancel receipt"), ShiftSwapCancellationFailure.Unconfirmed, false),
            Triple(RepositoryException(RepositoryErrorKind.UNAVAILABLE, "cancel"), ShiftSwapCancellationFailure.Unconfirmed, false),
            Triple(definite, null, true),
            Triple(RepositoryException(RepositoryErrorKind.UNAVAILABLE, "cancel"), null, true),
        )
        for ((failure, expectedFeedback, signsOut) in cases) {
            val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
            val shiftRepository = CountingShiftRepository()
            val messages = mutableListOf<Int>()
            val response = CompletableDeferred<Unit>()
            var attempts = 0
            val cancellationFailures = mutableListOf<ShiftSwapCancellationFailure>()
            val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
                override suspend fun cancelShiftSwapRequest(requestId: String) {
                    assertEquals(request.id, requestId)
                    attempts++
                    response.await()
                }
            }
            val actions = actions(
                state = state, shiftRepository = shiftRepository, swapRepository = repository, emitMessage = messages::add,
            )
            actions.cancelShiftSwapRequest(request.id) { cancellationFailures += it }
            runCurrent()
            assertTrue(state.value.isUpdatingShiftSwapRequest)
            assertEquals(request.id, state.value.cancellingShiftSwapRequestId)
            if (signsOut) state.value = state.value.toSignedOutSessionState(showSessionExpiredDialog = false)
            response.completeExceptionally(failure)
            advanceUntilIdle()

            assertEquals(1, attempts)
            assertEquals(listOfNotNull(expectedFeedback), cancellationFailures)
            assertTrue(messages.isEmpty())
            assertFalse(state.value.isUpdatingShiftSwapRequest)
            assertNull(state.value.cancellingShiftSwapRequestId)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())
            assertEquals(if (signsOut) emptyList() else listOf(request), state.value.shiftSwapRequests)
            assertEquals(0, shiftRepository.readCount)
        }
    }

    @Test
    fun `a same session refresh preserves the targeted cancellation until the acknowledgement`() = runTest {
        val request = swapRequest().copy(requesterUserId = "admin")
        val other = request.copy(id = "another-request", requestedShiftId = "another-shift")
        val cancelled = request.copy(status = ShiftSwapRequestStatus.CANCELLED)
        val state = MutableStateFlow(
            authorizedState().copy(sessionEnvironment = "develop", shiftSwapRequests = listOf(request, other)),
        )
        val response = CompletableDeferred<Unit>()
        val cancellations = mutableListOf<String>()
        val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
            override suspend fun cancelShiftSwapRequest(requestId: String) {
                cancellations += requestId
                response.await()
            }

            override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> = listOf(cancelled, other)
        }
        val actions = actions(state = state, swapRepository = repository)
        actions.cancelShiftSwapRequest(request.id)
        runCurrent()
        assertEquals(request.id, state.value.cancellingShiftSwapRequestId)
        val mode = state.value.mode as SessionMode.Authorized
        val unchangedAccess = resolveAuthorizedSessionAccessTransition(
            currentMode = mode, currentEnvironment = "develop", principal = mode.principal,
            member = mode.member, resolvedEnvironment = "develop",
        )
        state.value = state.value.reconcileAuthorizedShiftState(unchangedAccess)
        assertTrue(state.value.isUpdatingShiftSwapRequest)
        assertEquals(request.id, state.value.cancellingShiftSwapRequestId)
        actions.cancelShiftSwapRequest(request.id)
        actions.cancelShiftSwapRequest(other.id)
        runCurrent()
        assertEquals(listOf(request.id), cancellations)
        assertEquals(request.id, state.value.cancellingShiftSwapRequestId)

        response.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf(cancelled, other), state.value.shiftSwapRequests)
        assertFalse(state.value.isUpdatingShiftSwapRequest)
        assertNull(state.value.cancellingShiftSwapRequestId)
        assertEquals(listOf(request.id), cancellations)
    }

    @Test
    fun `confirmed cancellation keeps its readback error until retry reflects the same request`() = runTest {
        val request = swapRequest()
        val cancelled = request.copy(status = ShiftSwapRequestStatus.CANCELLED)
        val previousShift = shift("shift")
        val swapRepository = ConfirmingTransitionThenRejectingReadSwapRepository()
        val state = MutableStateFlow(
            authorizedState().copy(
                shiftsFeed = listOf(previousShift),
                shiftSwapRequests = listOf(request),
            ),
        )
        val messages = mutableListOf<Int>()
        val actions = actions(
            state = state,
            shiftRepository = StaticShiftRepository(listOf(previousShift)),
            swapRepository = swapRepository,
            automaticLoadRetryDelayMillis = 1L,
            emitMessage = messages::add,
        )

        actions.cancelShiftSwapRequest(request.id)
        advanceUntilIdle()
        actions.refreshShiftBoard()
        advanceUntilIdle()

        assertEquals(4, swapRepository.readCalls)
        assertEquals(listOf(previousShift), state.value.shiftsFeed)
        assertEquals(listOf(request), state.value.shiftSwapRequests)
        assertEquals(setOf(request.id), state.value.acknowledgedShiftSwapRequestIds)
        assertEquals(mapOf(request.id to AcknowledgedShiftSwapReadback.CANCELLATION), state.value.shiftSwapReadbackFailures)
        assertTrue(state.value.hasShiftsLoadFailure)
        assertFalse(state.value.isUpdatingShiftSwapRequest)
        actions.refreshShifts()
        advanceUntilIdle()
        assertEquals(6, swapRepository.readCalls)
        assertTrue(messages.isEmpty())

        for (staleSnapshot in listOf(emptyList(), listOf(request))) {
            swapRepository.requests = staleSnapshot
            actions.refreshShiftBoard()
            advanceUntilIdle()
            assertEquals(mapOf(request.id to AcknowledgedShiftSwapReadback.CANCELLATION), state.value.shiftSwapReadbackFailures)
            assertFalse(state.value.hasShiftsLoadFailure)
        }

        swapRepository.requests = listOf(cancelled)
        actions.refreshShiftBoard()
        advanceUntilIdle()
        assertEquals(9, swapRepository.readCalls)
        assertEquals(1, swapRepository.cancelCalls)
        assertEquals(listOf(cancelled), state.value.shiftSwapRequests)
        assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
        assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `each response acknowledgement keeps a readback card until retry finds the exact response`() = runTest {
        val candidate = ShiftSwapCandidate("admin", "candidate")
        val request = swapRequest().copy(requesterUserId = "requester", candidates = listOf(candidate))
        val previousShift = shift(candidate.shiftId)
        for (status in ShiftSwapResponseStatus.entries) {
            val response = ShiftSwapResponse(candidate.userId, candidate.shiftId, status, 2L)
            val reflected = request.copy(responses = listOf(response))
            val state = MutableStateFlow(
                authorizedState().copy(shiftsFeed = listOf(previousShift), shiftSwapRequests = listOf(request)),
            )
            val repository = ControlledSwapResponseRepository(reflected)
            val messages = mutableListOf<Int>()
            val pendingReadback = mapOf(request.id to AcknowledgedShiftSwapReadback.RESPONSE)
            val expectedCommands = listOf(Triple(request.id, candidate.shiftId, status))
            val actions = actions(
                state = state,
                shiftRepository = StaticShiftRepository(listOf(previousShift)),
                swapRepository = repository,
                emitMessage = messages::add,
                automaticLoadRetryDelayMillis = 1L,
            )
            repository.readback = { throw IOException("Readback is unavailable") }
            var availabilityAcknowledgements = 0

            when (status) {
                ShiftSwapResponseStatus.AVAILABLE -> actions.acceptShiftSwapRequest(request.id, candidate.shiftId) {
                    availabilityAcknowledgements++
                }
                ShiftSwapResponseStatus.UNAVAILABLE -> actions.rejectShiftSwapRequest(request.id, candidate.shiftId)
            }
            runCurrent()
            repository.responseResult.complete(Unit)
            advanceUntilIdle()

            assertEquals(if (status == ShiftSwapResponseStatus.AVAILABLE) 1 else 0, availabilityAcknowledgements)
            assertEquals(2, repository.readCalls)
            assertEquals(expectedCommands, repository.commands)
            assertEquals(setOf(request.id), state.value.acknowledgedShiftSwapRequestIds)
            assertEquals(pendingReadback, state.value.shiftSwapReadbackFailures)
            assertEquals(AcknowledgedShiftSwapReadback.RESPONSE, state.value.shiftSwapReadbackFailure)
            assertEquals(listOf(previousShift), state.value.shiftsFeed)
            assertTrue(state.value.hasShiftsLoadFailure)
            assertTrue(state.value.pendingShiftSwapAvailabilityChecks.isEmpty())
            assertTrue(messages.isEmpty())

            actions.refreshShiftBoard()
            advanceUntilIdle()

            assertEquals(4, repository.readCalls)
            assertEquals(pendingReadback, state.value.shiftSwapReadbackFailures)
            assertEquals(expectedCommands, repository.commands)
            assertTrue(messages.isEmpty())

            actions.refreshShifts()
            advanceUntilIdle()

            assertEquals(6, repository.readCalls)
            assertEquals(pendingReadback, state.value.shiftSwapReadbackFailures)
            assertTrue(messages.isEmpty())

            val oppositeStatus = when (status) {
                ShiftSwapResponseStatus.AVAILABLE -> ShiftSwapResponseStatus.UNAVAILABLE
                ShiftSwapResponseStatus.UNAVAILABLE -> ShiftSwapResponseStatus.AVAILABLE
            }
            val differentResponse = request.copy(responses = listOf(response.copy(status = oppositeStatus)))
            for (snapshot in listOf(emptyList(), listOf(request), listOf(differentResponse))) {
                repository.readback = { snapshot }
                actions.refreshShiftBoard()
                advanceUntilIdle()
                assertEquals(pendingReadback, state.value.shiftSwapReadbackFailures)
                assertEquals(setOf(request.id), state.value.acknowledgedShiftSwapRequestIds)
            }

            repository.readback = { listOf(reflected) }
            actions.refreshShiftBoard()
            advanceUntilIdle()

            assertEquals(10, repository.readCalls)
            assertEquals(expectedCommands, repository.commands)
            assertEquals(listOf(reflected), state.value.shiftSwapRequests)
            assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
            assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())
            assertFalse(state.value.hasShiftsLoadFailure)
            assertTrue(messages.isEmpty())
        }
    }

    @Test
    fun `a newer acknowledged readback retains an unfinished decline and prioritizes the cancellation`() = runTest {
        val candidate = ShiftSwapCandidate("admin", "candidate")
        val incoming = swapRequest().copy(requesterUserId = "requester", candidates = listOf(candidate))
        val outgoing = swapRequest().copy(id = "outgoing")
        val decline = ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.UNAVAILABLE, 2L)
        val reflected = listOf(incoming.copy(responses = listOf(decline)), outgoing.copy(status = ShiftSwapRequestStatus.CANCELLED))
        val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(incoming, outgoing)))
        val firstRead = CompletableDeferred<List<ShiftSwapRequest>>()
        val messages = mutableListOf<Int>()
        var reads = 0
        val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
            override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                reads++
                if (reads == 1) return firstRead.await()
                throw IOException("The newer read is unavailable")
            }
        }
        val actions = actions(state = state, swapRepository = repository, emitMessage = messages::add)

        actions.rejectShiftSwapRequest(incoming.id, candidate.shiftId)
        runCurrent()
        actions.cancelShiftSwapRequest(outgoing.id)
        runCurrent()
        firstRead.complete(reflected)
        advanceUntilIdle()

        assertEquals(2, reads)
        assertEquals(setOf(incoming.id, outgoing.id), state.value.acknowledgedShiftSwapRequestIds)
        assertEquals(
            mapOf(
                incoming.id to AcknowledgedShiftSwapReadback.RESPONSE,
                outgoing.id to AcknowledgedShiftSwapReadback.CANCELLATION,
            ),
            state.value.shiftSwapReadbackFailures,
        )
        assertEquals(AcknowledgedShiftSwapReadback.CANCELLATION, state.value.shiftSwapReadbackFailure)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `confirmed application reports readback failure only on the board and retry does not resubmit it`() = runTest {
        val candidate = ShiftSwapCandidate("other", "candidate")
        val alternateCandidate = ShiftSwapCandidate("alternate", candidate.shiftId)
        val candidates = listOf(candidate, alternateCandidate)
        val request = swapRequest().copy(
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 2L) },
        )
        val applied = request.copy(
            status = ShiftSwapRequestStatus.APPLIED,
            selectedCandidateUserId = candidate.userId,
            selectedCandidateShiftId = candidate.shiftId,
        )
        val previousShift = shift(request.requestedShiftId)
        val updatedShift = previousShift.copy(assignedUserIds = listOf(candidate.userId))
        val state = MutableStateFlow(
            authorizedState().copy(
                sessionEnvironment = "develop",
                shiftsFeed = listOf(previousShift),
                shiftSwapRequests = listOf(request),
            ),
        )
        val reply = CompletableDeferred<Unit>()
        val applications = mutableListOf<Pair<String, String>>()
        val messages = mutableListOf<Int>()
        var requestsAvailable = false
        var reads = 0
        val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
            override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) {
                applications += requestId to candidateShiftId
                reply.await()
            }

            override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                reads++
                if (!requestsAvailable) throw IOException("Readback is unavailable")
                return listOf(applied)
            }
        }
        val actions = actions(
            state = state,
            shiftRepository = StaticShiftRepository(listOf(updatedShift)),
            swapRepository = repository,
            automaticLoadRetryDelayMillis = 1L,
            emitMessage = messages::add,
        )

        actions.confirmShiftSwapRequest(request.id, candidate)
        runCurrent()
        val mode = state.value.mode as SessionMode.Authorized
        val unchangedAccess = resolveAuthorizedSessionAccessTransition(
            currentMode = mode, currentEnvironment = "develop", principal = mode.principal,
            member = mode.member, resolvedEnvironment = "develop",
        )
        state.value = state.value.reconcileAuthorizedShiftState(unchangedAccess)
        assertTrue(state.value.isUpdatingShiftSwapRequest)
        assertEquals(ShiftSwapApplication(request.id, candidate), state.value.confirmingShiftSwapApplication)
        actions.confirmShiftSwapRequest(request.id, alternateCandidate)
        runCurrent()
        assertEquals(listOf(request.id to candidate.shiftId), applications)
        assertEquals(0, reads)
        reply.complete(Unit)
        advanceUntilIdle()

        assertEquals(2, reads)
        assertNull(state.value.confirmingShiftSwapApplication)
        assertEquals(setOf(request.id), state.value.acknowledgedShiftSwapRequestIds)
        assertEquals(listOf(previousShift), state.value.shiftsFeed)
        assertEquals(listOf(request), state.value.shiftSwapRequests)
        assertTrue(state.value.hasShiftsLoadFailure)
        assertTrue(messages.isEmpty())

        requestsAvailable = true
        actions.refreshShiftBoard()
        advanceUntilIdle()

        assertEquals(3, reads)
        assertEquals(listOf(request.id to candidate.shiftId), applications)
        assertEquals(listOf(updatedShift), state.value.shiftsFeed)
        assertEquals(listOf(applied), state.value.shiftSwapRequests)
        assertTrue(state.value.acknowledgedShiftSwapRequestIds.isEmpty())
        assertFalse(state.value.hasShiftsLoadFailure)
        assertTrue(messages.isEmpty())

        requestsAvailable = false
        actions.refreshShifts()
        advanceUntilIdle()

        assertEquals(5, reads)
        assertEquals(listOf(R.string.feedback_unable_load_data), messages)
    }

    @Test
    fun `successful swap readback clears acknowledged transition suppression`() = runTest {
        val request = swapRequest()
        val cancelledRequest = request.copy(status = ShiftSwapRequestStatus.CANCELLED)
        val state = MutableStateFlow(
            authorizedState().copy(shiftSwapRequests = listOf(request)),
        )
        val actions = actions(
            state = state,
            swapRepository = ConfirmingCancelThenReadingSwapRepository(cancelledRequest),
        )

        actions.cancelShiftSwapRequest(request.id)
        advanceUntilIdle()

        assertEquals(emptySet<String>(), state.value.acknowledgedShiftSwapRequestIds)
        assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())
        assertEquals(listOf(cancelledRequest), state.value.shiftSwapRequests)
    }

    @Test
    fun `successful but stale swap readback keeps acknowledged transition suppressed`() = runTest {
        val request = swapRequest()
        val swapRepository = ConfirmingCancelThenReadingSwapRepository(request)
        val state = MutableStateFlow(
            authorizedState().copy(shiftSwapRequests = listOf(request)),
        )
        val actions = actions(state = state, swapRepository = swapRepository)

        actions.cancelShiftSwapRequest(request.id)
        advanceUntilIdle()
        actions.cancelShiftSwapRequest(request.id)
        advanceUntilIdle()

        assertEquals(setOf(request.id), state.value.acknowledgedShiftSwapRequestIds)
        assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())
        assertEquals(listOf(request), state.value.shiftSwapRequests)
        assertEquals(1, swapRepository.cancelCalls)

        swapRepository.failRead = true
        actions.refreshShiftBoard()
        advanceUntilIdle()
        assertTrue(state.value.hasShiftsLoadFailure)
        assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())
        assertEquals(setOf(request.id), state.value.acknowledgedShiftSwapRequestIds)
    }

    @Test
    fun `a board refresh that supersedes cancellation readback inherits only that operation`() = runTest {
        val request = swapRequest()
        val suspendedRead = CompletableDeferred<List<ShiftSwapRequest>>()
        val state = MutableStateFlow(authorizedState().copy(shiftSwapRequests = listOf(request)))
        var reads = 0
        val repository = object : ShiftSwapRequestRepository by StaticSwapRepository {
            override suspend fun cancelShiftSwapRequest(requestId: String) = Unit

            override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
                reads++
                if (reads == 1) return suspendedRead.await()
                throw IOException("board read failed")
            }
        }
        val actions = actions(state = state, swapRepository = repository)

        actions.cancelShiftSwapRequest(request.id)
        runCurrent()
        assertTrue(state.value.isLoadingShifts)
        assertTrue(state.value.shiftSwapReadbackFailures.isEmpty())

        actions.refreshShiftBoard(reuseInFlightRead = true)
        runCurrent()
        assertEquals(1, reads)
        assertTrue(state.value.isLoadingShifts)

        actions.refreshShiftBoard()
        runCurrent()
        assertEquals(mapOf(request.id to AcknowledgedShiftSwapReadback.CANCELLATION), state.value.shiftSwapReadbackFailures)

        suspendedRead.complete(listOf(request.copy(status = ShiftSwapRequestStatus.CANCELLED)))
        advanceUntilIdle()
        assertEquals(mapOf(request.id to AcknowledgedShiftSwapReadback.CANCELLATION), state.value.shiftSwapReadbackFailures)
        assertEquals(listOf(request), state.value.shiftSwapRequests)
    }

    @Test
    fun `session revocation clears all shift calendar and swap state`() {
        val state = authorizedState().copy(
            shiftsFeed = listOf(shift("shift")),
            deliveryCalendarOverrides = listOf(calendarOverride("2026-W31", DeliveryWeekday.FRIDAY)),
            defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
            shiftSwapRequests = listOf(swapRequest()),
            dismissedShiftSwapRequestIds = setOf("request"),
            acknowledgedShiftSwapRequestIds = setOf("request"),
            shiftSwapReadbackFailures = mapOf(
                "request" to AcknowledgedShiftSwapReadback.CANCELLATION,
                "decline" to AcknowledgedShiftSwapReadback.RESPONSE,
            ),
            pendingShiftSwapAvailabilityChecks = setOf(
                ShiftSwapAvailabilityCheck("request", ShiftSwapCandidate("admin", "shift"), ShiftSwapResponseStatus.AVAILABLE),
            ),
            pendingShiftSwapApplicationChecks = setOf("request"),
            acknowledgedShiftSwapCreates = mapOf("request" to "shift"),
            shiftSwapDraft = ShiftSwapDraft("shift", "reason"),
            shiftSwapCreateRejection = ShiftSwapCreateRejection(2L),
            isLoadingShifts = true,
            isLoadingDeliveryCalendar = true,
            isSavingDeliveryCalendar = true,
            isSubmittingShiftPlanningRequest = true,
            shiftSwapSubmissions = mapOf(
                "shift" to ShiftSwapSubmission(1L, ShiftSwapDraft("shift", "reason"), ShiftSwapSubmissionStatus.SENDING),
            ),
            isUpdatingShiftSwapRequest = true,
            cancellingShiftSwapRequestId = "request",
        ).toSignedOutSessionState(showSessionExpiredDialog = false)

        assertEquals(emptyList<ShiftAssignment>(), state.shiftsFeed)
        assertEquals(emptyList<DeliveryCalendarOverride>(), state.deliveryCalendarOverrides)
        assertEquals(null, state.defaultDeliveryDayOfWeek)
        assertEquals(emptyList<ShiftSwapRequest>(), state.shiftSwapRequests)
        assertEquals(emptySet<String>(), state.dismissedShiftSwapRequestIds)
        assertEquals(emptySet<String>(), state.acknowledgedShiftSwapRequestIds)
        assertTrue(state.shiftSwapReadbackFailures.isEmpty())
        assertTrue(state.pendingShiftSwapAvailabilityChecks.isEmpty())
        assertTrue(state.pendingShiftSwapApplicationChecks.isEmpty())
        assertEquals(emptyMap<String, String>(), state.acknowledgedShiftSwapCreates)
        assertTrue(state.shiftSwapSubmissions.isEmpty())
        assertEquals(null, state.shiftSwapCreateRejection)
        assertEquals(ShiftSwapDraft(), state.shiftSwapDraft)
        assertFalse(state.isLoadingShifts)
        assertFalse(state.isLoadingDeliveryCalendar)
        assertFalse(state.isSavingDeliveryCalendar)
        assertFalse(state.isSubmittingShiftPlanningRequest)
        assertFalse(state.isSavingShiftSwapRequest)
        assertFalse(state.isUpdatingShiftSwapRequest)
        assertNull(state.cancellingShiftSwapRequestId)
    }

    @Test
    fun `admin revocation invalidates session context and clears admin shift state`() {
        val blockedTarget = ShiftSwapTarget.Offer("request", ShiftSwapCandidate("admin", "shift"))
        val initialState = authorizedState().copy(
            ineligibleShiftSwapTargets = setOf(blockedTarget),
            sessionEpoch = 7L,
            shiftsFeed = listOf(shift("shift")),
            deliveryCalendarOverrides = listOf(calendarOverride("2026-W31", DeliveryWeekday.FRIDAY)),
            defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
            isLoadingDeliveryCalendar = true,
            isSavingDeliveryCalendar = true,
            isSubmittingShiftPlanningRequest = true,
            isUpdatingShiftSwapRequest = true,
            cancellingShiftSwapRequestId = "request",
        )
        val currentMode = initialState.mode as SessionMode.Authorized
        val nonAdminMember = currentMode.member.copy(roles = setOf(MemberRole.MEMBER))
        val transition = resolveAuthorizedSessionAccessTransition(
            currentMode = currentMode,
            currentEnvironment = "develop",
            principal = currentMode.principal,
            member = nonAdminMember,
            resolvedEnvironment = "develop",
        )

        val reconciled = initialState.reconcileAuthorizedShiftState(transition)

        assertEquals(8L, reconciled.sessionEpoch)
        assertEquals(initialState.shiftsFeed, reconciled.shiftsFeed)
        assertEquals(setOf(blockedTarget), reconciled.ineligibleShiftSwapTargets)
        assertEquals(emptyList<DeliveryCalendarOverride>(), reconciled.deliveryCalendarOverrides)
        assertEquals(null, reconciled.defaultDeliveryDayOfWeek)
        assertFalse(reconciled.isLoadingDeliveryCalendar)
        assertFalse(reconciled.isSavingDeliveryCalendar)
        assertFalse(reconciled.isSubmittingShiftPlanningRequest)
        assertFalse(reconciled.isUpdatingShiftSwapRequest)
        assertNull(reconciled.cancellingShiftSwapRequestId)
    }

    @Test
    fun `environment switch fences an in flight shift read from the previous path`() = runTest {
        val previousShift = shift("previous")
        val staleRepository = SuspendedShiftRepository(listOf(shift("stale")))
        val state = MutableStateFlow(
            authorizedState().copy(
                sessionEnvironment = "develop",
                shiftsFeed = listOf(previousShift),
                deliveryCalendarOverrides = listOf(calendarOverride("2026-W31", DeliveryWeekday.FRIDAY)),
                defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
                shiftSwapRequests = listOf(swapRequest()),
                dismissedShiftSwapRequestIds = setOf("request"),
                shiftSwapDraft = ShiftSwapDraft("shift", "reason"),
                nextDeliveryShift = previousShift,
            ),
        )
        val actions = actions(state = state, shiftRepository = staleRepository)

        actions.refreshShifts()
        staleRepository.awaitReadStarted()
        val currentMode = state.value.mode as SessionMode.Authorized
        val transition = resolveAuthorizedSessionAccessTransition(
            currentMode = currentMode,
            currentEnvironment = state.value.sessionEnvironment,
            principal = currentMode.principal,
            member = currentMode.member,
            resolvedEnvironment = "production",
        )
        state.value = state.value.reconcileAuthorizedShiftState(transition).copy(
            sessionEnvironment = "production",
        )
        staleRepository.completeRead()
        advanceUntilIdle()

        assertEquals(1L, state.value.sessionEpoch)
        assertEquals("production", state.value.sessionEnvironment)
        assertEquals(emptyList<ShiftAssignment>(), state.value.shiftsFeed)
        assertEquals(emptyList<DeliveryCalendarOverride>(), state.value.deliveryCalendarOverrides)
        assertEquals(null, state.value.defaultDeliveryDayOfWeek)
        assertEquals(emptyList<ShiftSwapRequest>(), state.value.shiftSwapRequests)
        assertEquals(emptySet<String>(), state.value.dismissedShiftSwapRequestIds)
        assertEquals(ShiftSwapDraft(), state.value.shiftSwapDraft)
        assertEquals(null, state.value.nextDeliveryShift)
        assertFalse(state.value.isLoadingShifts)
    }

    private suspend fun actions(
        state: MutableStateFlow<SessionUiState>,
        shiftRepository: ShiftRepository = StaticShiftRepository(emptyList()),
        calendarRepository: DeliveryCalendarRepository = StaticCalendarRepository,
        planningRepository: ShiftPlanningRequestRepository = ConfirmingPlanningRepository,
        inspectionRepository: ShiftPlanningInspectionRepository? =
            planningRepository as? ShiftPlanningInspectionRepository,
        swapRepository: ShiftSwapRequestRepository = StaticSwapRepository,
        emitMessage: (Int) -> Unit = {},
        automaticLoadRetryDelayMillis: Long? = null,
        scope: CoroutineScope? = null,
        nowMillisProvider: () -> Long = { 100L },
    ) = SessionShiftActions(
        uiState = state,
        scope = scope ?: CoroutineScope(kotlinx.coroutines.currentCoroutineContext()),
        shiftRepository = shiftRepository,
        deliveryCalendarRepository = calendarRepository,
        shiftPlanningRequestRepository = planningRepository,
        shiftPlanningInspectionRepository = inspectionRepository,
        shiftSwapRequestRepository = swapRepository,
        nowMillisProvider = nowMillisProvider,
        emitMessage = emitMessage,
        automaticLoadRetryDelayMillis = automaticLoadRetryDelayMillis,
    )

    private fun authorizedState(): SessionUiState {
        val admin = Member(
            id = "admin",
            displayName = "Admin",
            normalizedEmail = "admin@reguerta.test",
            authUid = "auth-admin",
            roles = setOf(MemberRole.MEMBER, MemberRole.ADMIN),
            isActive = true,
            producerCatalogEnabled = false,
        )
        return SessionUiState(
            mode = SessionMode.Authorized(
                principal = AuthPrincipal(uid = "auth-admin", email = admin.normalizedEmail),
                authenticatedMember = admin,
                member = admin,
                members = listOf(admin),
            ),
        )
    }

    private fun swapSubmissionState(draft: ShiftSwapDraft): SessionUiState = authorizedState().copy(
        shiftSwapDraft = draft,
        shiftsFeed = listOf(
            shift(draft.shiftId, memberId = "admin"),
            shift("candidate", memberId = "member-2", dateMillis = 2_000_000_000L),
        ),
    )

    private fun completedActivationObservation() = ShiftPlanningRequestObservation(
        id = "activate-request",
        bundleId = "bundle-2026",
        requestedByUserId = "admin",
        requestedAtMillis = 1L,
        mode = ShiftPlanningMode.ACTIVATE,
        status = ShiftPlanningRequestStatus.COMPLETED,
        completedSummary = null,
        failure = null,
        candidateReference = null,
    )

    private fun completedPreviewObservation() = ShiftPlanningRequestObservation(
        id = "preview-request",
        bundleId = "bundle-2026",
        requestedByUserId = "admin",
        requestedAtMillis = 1L,
        mode = ShiftPlanningMode.PREVIEW,
        status = ShiftPlanningRequestStatus.COMPLETED,
        completedSummary = ShiftPlanningCompletedSummary(
            bundleRevision = "bundle-revision-1",
            bundleDigest = PLANNING_DIGEST,
            delivery = ShiftPlanningSubplanSummary(2026, 54, listOf(2026, 2027)),
            market = ShiftPlanningSubplanSummary(2027, 30, listOf(2027)),
        ),
        failure = null,
        candidateReference = null,
    )

    private fun shift(
        id: String,
        memberId: String = "admin",
        dateMillis: Long = 1_000L,
        type: ShiftType = ShiftType.DELIVERY,
    ) = ShiftAssignment(
        id = id,
        type = type,
        dateMillis = dateMillis,
        assignedUserIds = listOf(memberId),
        helperUserId = null,
        status = ShiftStatus.PLANNED,
        source = "test",
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
    )

    private fun calendarOverride(weekKey: String, weekday: DeliveryWeekday): DeliveryCalendarOverride {
        val dayOffset = weekday.ordinal * 24L * 60L * 60L * 1_000L
        return DeliveryCalendarOverride(
            weekKey = weekKey,
            deliveryDateMillis = dayOffset,
            ordersBlockedDateMillis = dayOffset + 1L,
            ordersOpenAtMillis = dayOffset + 2L,
            ordersCloseAtMillis = dayOffset + 3L,
            updatedBy = "admin",
            updatedAtMillis = 1L,
        )
    }

    private fun swapRequest() = ShiftSwapRequest(
        id = "request",
        requestedShiftId = "shift",
        requesterUserId = "admin",
        reason = "reason",
        status = com.reguerta.user.domain.shifts.ShiftSwapRequestStatus.OPEN,
        candidates = emptyList(),
        responses = emptyList(),
        selectedCandidateUserId = null,
        selectedCandidateShiftId = null,
        requestedAtMillis = 1L,
        confirmedAtMillis = null,
        appliedAtMillis = null,
    )
}

private class StaticShiftRepository(private val shifts: List<ShiftAssignment>) : ShiftRepository {
    override suspend fun getAllShifts(): List<ShiftAssignment> = shifts
}

private object RejectingShiftRepository : ShiftRepository {
    override suspend fun getAllShifts(): List<ShiftAssignment> = throw IOException("read failed")
}

private class QueuedShiftRepository(
    private val readResults: ArrayDeque<Result<List<ShiftAssignment>>>,
) : ShiftRepository {
    override suspend fun getAllShifts(): List<ShiftAssignment> = readResults.removeFirst().getOrThrow()
}

private class SuspendedShiftRepository(private val result: List<ShiftAssignment>) : ShiftRepository {
    private val started = CompletableDeferred<Unit>()
    private val release = CompletableDeferred<Unit>()

    override suspend fun getAllShifts(): List<ShiftAssignment> {
        started.complete(Unit)
        release.await()
        return result
    }

    suspend fun awaitReadStarted() = started.await()

    fun completeRead() {
        release.complete(Unit)
    }
}

private object StaticSwapRepository : ShiftSwapRequestRepository {
    override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> = emptyList()
    override suspend fun createShiftSwapRequest(requestedShiftId: String, reason: String): String = "request"
    override suspend fun respondToShiftSwapRequest(requestId: String, candidateShiftId: String, response: ShiftSwapResponseStatus) = Unit
    override suspend fun cancelShiftSwapRequest(requestId: String) = Unit
    override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) = Unit
}

private class ConfirmingCreateThenRejectingReadSwapRepository : ShiftSwapRequestRepository by StaticSwapRepository {
    var createCalls = 0

    override suspend fun createShiftSwapRequest(requestedShiftId: String, reason: String): String {
        createCalls += 1
        return "request"
    }

    override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> = throw IOException("read failed")
}

private class ConfirmingCreateThenReadingSwapRepository(
    private val request: ShiftSwapRequest,
) : ShiftSwapRequestRepository by StaticSwapRepository {
    var createCalls = 0

    override suspend fun createShiftSwapRequest(requestedShiftId: String, reason: String): String {
        createCalls += 1
        return request.id
    }

    override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> = listOf(request)
}

private class ControlledSwapResponseRepository(
    reflected: ShiftSwapRequest,
) : ShiftSwapRequestRepository by StaticSwapRepository {
    val commands = mutableListOf<Triple<String, String, ShiftSwapResponseStatus>>()
    val responseResult = CompletableDeferred<Unit>()
    var readback: suspend () -> List<ShiftSwapRequest> = { listOf(reflected) }
    var readCalls = 0
        private set

    override suspend fun respondToShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        response: ShiftSwapResponseStatus,
    ) {
        commands += Triple(requestId, candidateShiftId, response)
        responseResult.await()
    }

    override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
        readCalls++
        return readback()
    }
}

private class ControlledSwapSubmissionRepository : ShiftSwapRequestRepository by StaticSwapRepository {
    val creates = mutableListOf<ShiftSwapDraft>()
    val created = CompletableDeferred<String>()
    val reads = mutableListOf<CompletableDeferred<List<ShiftSwapRequest>>>()

    override suspend fun createShiftSwapRequest(requestedShiftId: String, reason: String): String {
        creates += ShiftSwapDraft(requestedShiftId, reason)
        return created.await()
    }

    override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
        val read = CompletableDeferred<List<ShiftSwapRequest>>()
        reads += read
        return read.await()
    }
}

private object CancellingSwapRepository : ShiftSwapRequestRepository by StaticSwapRepository {
    override suspend fun createShiftSwapRequest(requestedShiftId: String, reason: String): String =
        throw CancellationException("cancelled")
}

private class ConfirmingTransitionThenRejectingReadSwapRepository : ShiftSwapRequestRepository by StaticSwapRepository {
    var cancelCalls = 0
    var readCalls = 0
    var requests: List<ShiftSwapRequest>? = null

    override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
        readCalls += 1
        return requests ?: throw IOException("read failed")
    }

    override suspend fun cancelShiftSwapRequest(requestId: String) {
        cancelCalls += 1
    }
}

private class ConfirmingCancelThenReadingSwapRepository(
    private val request: ShiftSwapRequest,
) : ShiftSwapRequestRepository by StaticSwapRepository {
    var cancelCalls = 0
    var failRead = false

    override suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest> {
        if (failRead) throw IOException("read failed")
        return listOf(request)
    }

    override suspend fun cancelShiftSwapRequest(requestId: String) {
        cancelCalls += 1
    }
}

private object StaticCalendarRepository : DeliveryCalendarRepository {
    override suspend fun getDefaultDeliveryDayOfWeek(): DeliveryWeekday? = DeliveryWeekday.WEDNESDAY
    override suspend fun getAllOverrides(): List<DeliveryCalendarOverride> = emptyList()
    override suspend fun upsertOverride(override: DeliveryCalendarOverride): DeliveryCalendarOverride = override
    override suspend fun deleteOverride(weekKey: String) = Unit
}

private class ConfirmingThenRejectingReadCalendarRepository : DeliveryCalendarRepository {
    override suspend fun getDefaultDeliveryDayOfWeek(): DeliveryWeekday? = throw IOException("read failed")
    override suspend fun getAllOverrides(): List<DeliveryCalendarOverride> = throw IOException("read failed")
    override suspend fun upsertOverride(override: DeliveryCalendarOverride): DeliveryCalendarOverride = override
    override suspend fun deleteOverride(weekKey: String) = Unit
}

private object RejectingCalendarWriteRepository : DeliveryCalendarRepository by StaticCalendarRepository {
    override suspend fun upsertOverride(override: DeliveryCalendarOverride): DeliveryCalendarOverride =
        throw IOException("write failed")

    override suspend fun deleteOverride(weekKey: String) = throw IOException("write failed")
}

private object ConfirmingPlanningRepository : ShiftPlanningRequestRepository {
    override suspend fun submitShiftPlanningRequest(request: ShiftPlanningRequest): ShiftPlanningRequest = request
}

private class ControlledPlanningInspectionRepository : ShiftPlanningInspectionRepository {
    private val observations = MutableStateFlow<List<ShiftPlanningRequestObservation>>(emptyList())
    val subscriptions = mutableListOf<Pair<String, String?>>()
    val environments = mutableListOf<String?>()
    var sourceFailuresRemaining = 0
    var candidateFailuresRemaining = 0
    var candidateReads = 0
    var candidate: ShiftPlanningCandidate? = null

    override fun observeRequest(requestedByUserId: String, requestId: String?, environment: String?) = flow {
        subscriptions += requestedByUserId to requestId
        environments += environment
        if (sourceFailuresRemaining > 0) {
            sourceFailuresRemaining -= 1
            throw IOException("temporary source failure")
        }
        observations.collect { all ->
            emit(all.filter { it.requestedByUserId == requestedByUserId }
                .filter { requestId == null || it.id == requestId }
                .maxByOrNull { it.requestedAtMillis })
        }
    }

    override suspend fun getStagedCandidate(reference: ShiftPlanningCandidateReference): ShiftPlanningCandidate {
        candidateReads += 1
        if (candidateFailuresRemaining > 0) {
            candidateFailuresRemaining -= 1
            throw IOException("temporary candidate failure")
        }
        return requireNotNull(candidate)
    }

    fun emit(observation: ShiftPlanningRequestObservation?) {
        observations.value = observation?.let { next ->
            observations.value.filterNot { it.id == next.id } + next
        }.orEmpty()
    }
}

private class CountingShiftRepository(
    private val shiftsByRead: ArrayDeque<List<ShiftAssignment>> = ArrayDeque(),
) : ShiftRepository {
    var readCount = 0

    override suspend fun getAllShifts(): List<ShiftAssignment> {
        readCount += 1
        return shiftsByRead.removeFirstOrNull().orEmpty()
    }
}

private class AmbiguousFirstPlanningRepository : ShiftPlanningRequestRepository {
    val ids = mutableListOf<String>()

    override suspend fun submitShiftPlanningRequest(request: ShiftPlanningRequest): ShiftPlanningRequest {
        ids += request.id
        if (ids.size == 1) throw IOException("ambiguous")
        return request
    }
}

private class RecordingPlanningRepository : ShiftPlanningRequestRepository {
    val requests = mutableListOf<ShiftPlanningRequest>()

    override suspend fun submitShiftPlanningRequest(request: ShiftPlanningRequest): ShiftPlanningRequest {
        requests += request
        return request
    }
}

private const val PLANNING_DIGEST =
    "shift-planning:v1:sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
