package com.reguerta.user.presentation.shiftcoverage

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageAdministration
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageAdministrationCommand
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageCommand
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageFailure
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageRepository
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSession
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class CoverageDetailRefresh { Loading, Failure, AwaitingRetry, AccessWithdrawn }

internal data class ShiftCoverageState(
    val session: ShiftCoverageSession? = null,
    val snapshot: ShiftCoverageSnapshot? = null,
    val pendingCommand: ShiftCoverageCommand? = null,
    val administration: ShiftCoverageAdministration? = null,
    val pendingAdministration: ShiftCoverageAdministrationCommand? = null,
    val isAdministration: Boolean = false,
    val failure: ShiftCoverageFailure? = null,
    val detailRefresh: CoverageDetailRefresh? = null,
    val acceptanceRejectedBySession: Boolean = false,
    val isBusy: Boolean = false,
) {
    val hasPendingMutation: Boolean get() = pendingCommand != null || pendingAdministration != null
}

/** Caller owns structured coroutines. All entry points and state changes belong to the UI dispatcher. */
@MainThread
internal class ShiftCoverageViewModel(private val repository: ShiftCoverageRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(ShiftCoverageState())
    val state = mutableState.asStateFlow()
    private var detailEventId: String? = null
    private var overviewRequested = false
    private var generation = 0L
    private var receivedAtNanos = System.nanoTime()

    val nowMillis: Long
        get() = (state.value.administration?.serverTimeMillis ?: state.value.snapshot?.serverTimeMillis ?: 0) + (System.nanoTime() - receivedAtNanos) / 1_000_000

    fun bind(session: ShiftCoverageSession?) {
        if (state.value.session == session) return
        generation++
        detailEventId = null
        overviewRequested = false
        mutableState.value = ShiftCoverageState(session = session)
    }

    suspend fun refresh() {
        if (state.value.isAdministration) loadAdministration() else load(detailEventId)
    }

    suspend fun refreshDetail(caseId: String) {
        val current = state.value
        if (current.detailRefresh == CoverageDetailRefresh.Failure ||
            current.detailRefresh == CoverageDetailRefresh.AccessWithdrawn) return
        val hasCachedCase = current.snapshot?.cases?.any { it.caseId == caseId } == true
        if (current.isAdministration || current.hasPendingMutation || !hasCachedCase) {
            refresh()
            return
        }
        load(detailEventId, isDetailRefresh = true)
    }

    fun dismissDetailRefreshFailure() {
        if (state.value.detailRefresh == CoverageDetailRefresh.Failure) {
            mutableState.value = state.value.copy(detailRefresh = CoverageDetailRefresh.AwaitingRetry)
        }
    }

    suspend fun openAdministration() {
        if (state.value.isBusy || state.value.hasPendingMutation || state.value.snapshot?.isAdmin != true) return
        mutableState.value = state.value.copy(isAdministration = true)
        detailEventId = null
        loadAdministration()
    }

    suspend fun refreshOverview() {
        overviewRequested = true
        if (state.value.isBusy) {
            if (state.value.detailRefresh == CoverageDetailRefresh.Loading) {
                mutableState.value = state.value.copy(snapshot = null)
            }
            return
        }
        overviewRequested = false
        detailEventId = null
        mutableState.value = state.value.copy(isAdministration = false, administration = null)
        load(null)
    }

    suspend fun openNotification(eventId: String): String? {
        if (state.value.hasPendingMutation || state.value.isAdministration) return null
        return load(eventId)
    }

    private suspend fun load(eventId: String?, isDetailRefresh: Boolean = false): String? {
        val current = state.value
        val session = current.session ?: return null
        if (current.isBusy) return null
        val owner = generation
        mutableState.value = current.copy(
            isBusy = true,
            snapshot = current.snapshot.takeIf { isDetailRefresh },
            failure = null,
            detailRefresh = CoverageDetailRefresh.Loading.takeIf { isDetailRefresh },
        )
        var selectedCaseId: String? = null
        try {
            val result = if (eventId == null) repository.read(null, session) else repository.readNotification(eventId, session)
            if (owner != generation) return null
            currentCoroutineContext().ensureActive()
            receivedAtNanos = System.nanoTime()
            mutableState.value = state.value.copy(snapshot = result, detailRefresh = null)
            detailEventId = eventId
            selectedCaseId = result.notification?.caseId
        } catch (error: Exception) {
            if (isDetailRefresh && error is CancellationException) throw error
            if (owner == generation) {
                if (isDetailRefresh && !overviewRequested && canRetainDetailAfterReadFailure(error)) {
                    currentCoroutineContext().ensureActive()
                    mutableState.value = state.value.copy(detailRefresh = CoverageDetailRefresh.Failure)
                } else {
                    val accessWithdrawn = isDetailRefresh &&
                        (error == ShiftCoverageFailure.Disabled || error == ShiftCoverageFailure.ReadAccessWithdrawn)
                    if (accessWithdrawn) detailEventId = null
                    mutableState.value = state.value.copy(
                        snapshot = null,
                        detailRefresh = CoverageDetailRefresh.AccessWithdrawn.takeIf { accessWithdrawn },
                    )
                    record(error)
                }
            }
        } finally {
            if (owner == generation) {
                val latest = state.value
                val refresh = if (latest.detailRefresh == CoverageDetailRefresh.Loading) current.detailRefresh else latest.detailRefresh
                mutableState.value = latest.copy(isBusy = false, detailRefresh = refresh)
            }
        }
        if (owner != generation) return null
        if (overviewRequested) {
            refreshOverview()
            return null
        }
        return selectedCaseId
    }

    private fun canRetainDetailAfterReadFailure(error: Exception): Boolean = when (error) {
        ShiftCoverageFailure.SessionChanged, ShiftCoverageFailure.Disabled, ShiftCoverageFailure.ReadAccessWithdrawn,
        ShiftCoverageFailure.LocalOnly, is ShiftCoverageFailure.Rejected -> false
        else -> true
    }

    suspend fun submit(command: ShiftCoverageCommand) {
        val current = state.value
        val session = current.session ?: return
        if (current.isBusy || current.snapshot == null || current.hasPendingMutation || current.isAdministration ||
            current.detailRefresh != null) return
        mutableState.value = current.copy(pendingCommand = command)
        executePending(session, isRetry = false)
    }

    suspend fun retryPending() {
        val current = state.value
        val session = current.session ?: return
        if (current.isBusy || !current.hasPendingMutation) return
        if (current.pendingAdministration != null) executePendingAdministration(session) else executePending(session, isRetry = true)
    }

    private suspend fun executePending(session: ShiftCoverageSession, isRetry: Boolean) {
        val command = state.value.pendingCommand ?: return
        val owner = generation
        mutableState.value = state.value.copy(isBusy = true, snapshot = null, failure = null)
        try {
            repository.execute(command, session)
            if (owner != generation) return
            // A read-back failure cannot turn an acknowledged command back into an uncertain write.
            mutableState.value = state.value.copy(pendingCommand = null)
            currentCoroutineContext().ensureActive()
            val eventId = detailEventId
            val result = if (eventId == null) repository.read(null, session) else repository.readNotification(eventId, session)
            if (owner != generation) return
            currentCoroutineContext().ensureActive()
            receivedAtNanos = System.nanoTime()
            mutableState.value = state.value.copy(snapshot = result)
        } catch (error: Exception) {
            if (owner != generation) return
            // A rejected read-back or retry does not establish whether the original offer was accepted.
            val initialAcceptance = command.action == ShiftCoverageCommand.Action.accept && !isRetry && state.value.pendingCommand != null
            if (error is ShiftCoverageFailure.Rejected && error.status in listOf(400, 401, 403, 409)) {
                mutableState.value = state.value.copy(pendingCommand = null)
            }
            record(error, initialAcceptance)
        } finally {
            if (owner == generation) mutableState.value = state.value.copy(isBusy = false)
        }
        if (owner == generation && overviewRequested) refreshOverview()
    }
    private suspend fun loadAdministration() {
        val session = state.value.session ?: return
        if (state.value.isBusy) return
        val owner = generation
        mutableState.value = state.value.copy(isBusy = true, administration = null, snapshot = null, failure = null)
        try {
            val result = repository.readAdministration(session)
            if (owner != generation) return
            currentCoroutineContext().ensureActive()
            receivedAtNanos = System.nanoTime()
            mutableState.value = state.value.copy(administration = result)
        } catch (error: Exception) {
            if (owner == generation) record(error)
        } finally {
            if (owner == generation) mutableState.value = state.value.copy(isBusy = false)
        }
        if (owner == generation && overviewRequested) refreshOverview()
    }

    suspend fun submitAdministration(command: ShiftCoverageAdministrationCommand) {
        val current = state.value
        val session = current.session ?: return
        val snapshot = current.administration ?: return
        if (current.isBusy || current.hasPendingMutation || !current.isAdministration || !snapshot.isAdmin) return
        val allowed = when (command.action) {
            ShiftCoverageAdministrationCommand.Action.reconcileMembership -> snapshot.membershipWritable &&
                snapshot.members.any { it.userId == command.userId && it.membershipRevision == command.expectedRevision &&
                    it.contextDigest == command.expectedContextDigest && (command.permanentDepartureReason == null ||
                    it.allowsPermanentDeparture) }
            ShiftCoverageAdministrationCommand.Action.authorizeDeliverySpacingException -> snapshot.spacingCandidates.any {
                it.id == command.proposalId && it.userId == command.userId && it.contextDigest == command.expectedContextDigest &&
                    it.planningRequestId == command.planningRequestId && it.previousDate == command.previousDate &&
                    it.previousRoundNumber == command.previousRoundNumber && it.date == command.date && it.roundNumber == command.roundNumber
            }
        }
        if (!allowed) return
        mutableState.value = current.copy(pendingAdministration = command)
        executePendingAdministration(session)
    }

    private suspend fun executePendingAdministration(session: ShiftCoverageSession) {
        val command = state.value.pendingAdministration ?: return
        val owner = generation
        mutableState.value = state.value.copy(isBusy = true, snapshot = null, administration = null, failure = null)
        try {
            repository.executeAdministration(command, session)
            if (owner != generation) return
            // The acknowledged write is never replayed because a subsequent read failed.
            mutableState.value = state.value.copy(pendingAdministration = null)
            currentCoroutineContext().ensureActive()
            val overview = repository.read(null, session)
            if (owner != generation) return
            currentCoroutineContext().ensureActive()
            val administration = repository.readAdministration(session)
            if (owner != generation) return
            currentCoroutineContext().ensureActive()
            receivedAtNanos = System.nanoTime()
            mutableState.value = state.value.copy(snapshot = overview, administration = administration)
        } catch (error: Exception) {
            if (owner != generation) return
            if (error is ShiftCoverageFailure.Rejected && error.status in listOf(400, 401, 403, 409)) {
                mutableState.value = state.value.copy(pendingAdministration = null)
            }
            record(error)
        } finally {
            if (owner == generation) mutableState.value = state.value.copy(isBusy = false)
        }
        if (owner == generation && overviewRequested) refreshOverview()
    }

    private fun record(error: Exception, initialAcceptance: Boolean = false) {
        val failure = error as? ShiftCoverageFailure ?: ShiftCoverageFailure.Unavailable
        val accessRejected = failure is ShiftCoverageFailure.Rejected && failure.status in listOf(401, 403)
        if (failure == ShiftCoverageFailure.SessionChanged || accessRejected) {
            bind(null)
        }
        mutableState.value = state.value.copy(failure = failure, acceptanceRejectedBySession = initialAcceptance && accessRejected)
    }
}
