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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class CoverageDetailRefresh { Loading, Failure, AwaitingRetry }
internal enum class CoverageAdministrationRecovery {
    ReadFailed,
    MemberDetailsChanged,
    DeliveryProposalChanged,
    SpacingAuthorizationReadFailed,
}

internal data class ShiftCoverageState(
    val session: ShiftCoverageSession? = null,
    val snapshot: ShiftCoverageSnapshot? = null,
    val pendingCommand: ShiftCoverageCommand? = null,
    val administration: ShiftCoverageAdministration? = null,
    val pendingAdministration: ShiftCoverageAdministrationCommand? = null,
    val isAdministration: Boolean = false,
    val failure: ShiftCoverageFailure? = null,
    val failedOverviewRead: Boolean = false,
    val administrationRecovery: CoverageAdministrationRecovery? = null,
    val overviewNotificationOpenFailed: Boolean = false,
    val detailRefresh: CoverageDetailRefresh? = null,
    val detailAccessWithdrawn: Boolean = false,
    val acceptanceRejectedBySession: Boolean = false,
    val isBusy: Boolean = false,
    val isLoadingEmptyOverview: Boolean = false,
) {
    val hasPendingMutation: Boolean get() = pendingCommand != null || pendingAdministration != null
    val canRetryOverviewRead: Boolean get() = failedOverviewRead && session != null && snapshot == null &&
        !isAdministration && !isBusy && !hasPendingMutation && !acceptanceRejectedBySession
    val availableAdministrationRecovery: CoverageAdministrationRecovery? get() = administrationRecovery.takeIf {
        session != null && administration == null && isAdministration && !isBusy && !hasPendingMutation && !detailAccessWithdrawn
    }
}

/** Caller owns structured coroutines. All entry points and state changes belong to the UI dispatcher. */
@MainThread
internal class ShiftCoverageViewModel(private val repository: ShiftCoverageRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(ShiftCoverageState())
    val state = mutableState.asStateFlow()
    private var detailEventId: String? = null
    private var overviewRequested = false
    private var generation = 0L
    private var visitRevision = 0L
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
        if (state.value.detailAccessWithdrawn) return
        if (state.value.isAdministration) loadAdministration() else load(detailEventId)
    }

    suspend fun refreshDetail(caseId: String) {
        val current = state.value
        val hasCachedCase = current.snapshot?.cases?.any { it.caseId == caseId } == true
        if (current.detailAccessWithdrawn || current.detailRefresh == CoverageDetailRefresh.Failure) return
        if (current.isAdministration || current.hasPendingMutation || !hasCachedCase) {
            refresh()
            return
        }
        load(detailEventId, CoverageRead.DetailRefresh)
    }

    fun dismissDetailRefreshFailure() {
        if (state.value.detailRefresh == CoverageDetailRefresh.Failure) {
            mutableState.value = state.value.copy(detailRefresh = CoverageDetailRefresh.AwaitingRetry)
        }
    }

    fun startNewVisit() {
        visitRevision++
        val current = state.value
        when {
            current.detailAccessWithdrawn -> mutableState.value = current.copy(detailAccessWithdrawn = false, failure = null)
            current.administrationRecovery == CoverageAdministrationRecovery.SpacingAuthorizationReadFailed ->
                mutableState.value = current.copy(administrationRecovery = null, failure = null)
        }
    }

    suspend fun openAdministration() {
        val current = state.value
        if (current.isBusy || current.hasPendingMutation || current.overviewNotificationOpenFailed ||
            current.snapshot?.isAdmin != true) return
        mutableState.value = state.value.copy(isAdministration = true)
        detailEventId = null
        loadAdministration()
    }

    suspend fun reloadAdministration(expectedRecovery: CoverageAdministrationRecovery) {
        if (state.value.availableAdministrationRecovery == expectedRecovery) loadAdministration()
    }

    suspend fun refreshOverview() {
        if (state.value.detailAccessWithdrawn) return
        overviewRequested = true
        if (state.value.isBusy) {
            if (state.value.detailRefresh == CoverageDetailRefresh.Loading) {
                detailEventId = null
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
        if (state.value.hasPendingMutation || state.value.isAdministration || state.value.detailAccessWithdrawn) return null
        return load(eventId)
    }

    suspend fun openOverviewNotification(eventId: String): String? {
        val current = state.value
        val overview = current.snapshot ?: return null
        if (current.isAdministration || current.hasPendingMutation || current.overviewNotificationOpenFailed ||
            overview.notification != null || overview.notifications.none { it.eventId == eventId }) return null
        return load(eventId, CoverageRead.OverviewNotification)
    }

    fun dismissOverviewNotificationFailure() {
        mutableState.value = state.value.copy(overviewNotificationOpenFailed = false)
    }

    private enum class CoverageRead { Standard, OverviewNotification, DetailRefresh }

    private suspend fun load(eventId: String?, read: CoverageRead = CoverageRead.Standard): String? {
        val current = state.value
        val session = current.session ?: return null
        if (current.isBusy) return null
        val owner = generation
        mutableState.value = current.copy(
            isBusy = true,
            snapshot = current.snapshot.takeUnless { read == CoverageRead.Standard },
            failure = null,
            failedOverviewRead = false,
            administrationRecovery = null,
            overviewNotificationOpenFailed = false,
            detailRefresh = CoverageDetailRefresh.Loading.takeIf { read == CoverageRead.DetailRefresh },
            isLoadingEmptyOverview = read == CoverageRead.Standard && eventId == null &&
                current.snapshot == null && !current.hasPendingMutation,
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
            if (owner == generation) {
                if (read != CoverageRead.Standard && canRetainSnapshotAfterReadFailure(error, read)) {
                    if (error is CancellationException) throw error
                    currentCoroutineContext().ensureActive()
                    mutableState.value = state.value.copy(
                        overviewNotificationOpenFailed = read == CoverageRead.OverviewNotification,
                        detailRefresh = CoverageDetailRefresh.Failure.takeIf { read == CoverageRead.DetailRefresh },
                    )
                } else {
                    val accessWithdrawn = read == CoverageRead.DetailRefresh && error == ShiftCoverageFailure.Disabled
                    if (accessWithdrawn) {
                        // The admission decision invalidates cached data even if the detail has already closed.
                        detailEventId = null
                        mutableState.value = state.value.copy(snapshot = null)
                        currentCoroutineContext().ensureActive()
                        overviewRequested = false
                    }
                    mutableState.value = state.value.copy(
                        snapshot = null,
                        detailRefresh = null,
                        detailAccessWithdrawn = accessWithdrawn,
                    )
                    record(error, duringOverviewRead = eventId == null)
                }
            }
        } finally {
            if (owner == generation) {
                val latest = state.value
                mutableState.value = latest.copy(
                    isBusy = false,
                    isLoadingEmptyOverview = false,
                    detailRefresh = if (latest.detailRefresh == CoverageDetailRefresh.Loading) {
                        current.detailRefresh
                    } else {
                        latest.detailRefresh
                    },
                )
            }
        }
        if (owner != generation) return null
        if (overviewRequested) {
            refreshOverview()
            return null
        }
        return selectedCaseId
    }

    private fun canRetainSnapshotAfterReadFailure(error: Exception, read: CoverageRead): Boolean = when (error) {
        ShiftCoverageFailure.SessionChanged, ShiftCoverageFailure.Disabled, ShiftCoverageFailure.LocalOnly -> false
        is ShiftCoverageFailure.Rejected -> read == CoverageRead.OverviewNotification &&
            error.status !in listOf(401, 403)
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
        val current = state.value
        val session = current.session ?: return
        if (current.isBusy) return
        val owner = generation
        val visit = visitRevision
        val followsSpacingAuthorization = current.administrationRecovery == CoverageAdministrationRecovery.SpacingAuthorizationReadFailed
        mutableState.value = current.copy(
            isBusy = true, administration = null, snapshot = null, failure = null, administrationRecovery = null,
        )
        try {
            val result = repository.readAdministration(session)
            if (owner != generation) return
            currentCoroutineContext().ensureActive()
            receivedAtNanos = System.nanoTime()
            mutableState.value = state.value.copy(administration = result)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (owner == generation) {
                record(
                    error,
                    duringAdministrationRead = true,
                    followsSpacingAuthorization = followsSpacingAuthorization && visit == visitRevision &&
                        !overviewRequested && currentCoroutineContext().isActive,
                )
            }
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
        val visit = visitRevision
        var canReportSpacingAuthorization = false
        mutableState.value = state.value.copy(
            isBusy = true, snapshot = null, administration = null, failure = null, administrationRecovery = null,
        )
        try {
            repository.executeAdministration(command, session)
            if (owner != generation) return
            // The acknowledged write is never replayed because a subsequent read failed.
            mutableState.value = state.value.copy(pendingAdministration = null)
            canReportSpacingAuthorization = command.action == ShiftCoverageAdministrationCommand.Action.authorizeDeliverySpacingException
            currentCoroutineContext().ensureActive()
            val overview = repository.read(null, session)
            if (owner != generation) return
            currentCoroutineContext().ensureActive()
            canReportSpacingAuthorization = canReportSpacingAuthorization && overview.isAdmin
            val administration = repository.readAdministration(session)
            if (owner != generation) return
            currentCoroutineContext().ensureActive()
            receivedAtNanos = System.nanoTime()
            mutableState.value = state.value.copy(snapshot = overview, administration = administration)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (owner != generation) return
            // After acknowledgment, a read-back failure cannot be a rejection of the submitted change.
            val rejectedCommand = command.takeIf { state.value.pendingAdministration == it }
            if (error is ShiftCoverageFailure.Rejected && error.status in listOf(400, 401, 403, 409)) {
                mutableState.value = state.value.copy(pendingAdministration = null)
            }
            record(
                error,
                rejectedAdministrationCommand = rejectedCommand,
                followsSpacingAuthorization = canReportSpacingAuthorization && visit == visitRevision &&
                    !overviewRequested && currentCoroutineContext().isActive,
            )
        } finally {
            if (owner == generation) mutableState.value = state.value.copy(isBusy = false)
        }
        if (owner == generation && overviewRequested) refreshOverview()
    }

    private fun record(
        error: Exception,
        initialAcceptance: Boolean = false,
        duringOverviewRead: Boolean = false,
        duringAdministrationRead: Boolean = false,
        rejectedAdministrationCommand: ShiftCoverageAdministrationCommand? = null,
        followsSpacingAuthorization: Boolean = false,
    ) {
        val failure = error as? ShiftCoverageFailure ?: ShiftCoverageFailure.Unavailable
        val accessRejected = failure is ShiftCoverageFailure.Rejected && failure.status in listOf(401, 403)
        val recoverableReadFailure = failure == ShiftCoverageFailure.Unavailable || failure == ShiftCoverageFailure.InvalidResponse
        val administrationRecovery = when {
            followsSpacingAuthorization && recoverableReadFailure -> CoverageAdministrationRecovery.SpacingAuthorizationReadFailed
            duringAdministrationRead && recoverableReadFailure -> CoverageAdministrationRecovery.ReadFailed
            rejectedAdministrationCommand == null || failure !is ShiftCoverageFailure.Rejected || failure.status != 409 -> null
            rejectedAdministrationCommand.action == ShiftCoverageAdministrationCommand.Action.reconcileMembership &&
                rejectedAdministrationCommand.permanentDepartureReason == null &&
                failure.code in setOf("membership_revision_conflict", "administration_context_changed") ->
                CoverageAdministrationRecovery.MemberDetailsChanged
            rejectedAdministrationCommand.action == ShiftCoverageAdministrationCommand.Action.authorizeDeliverySpacingException &&
                failure.code == "coverage_administration_context_changed" -> CoverageAdministrationRecovery.DeliveryProposalChanged
            else -> null
        }
        if (failure == ShiftCoverageFailure.SessionChanged || accessRejected) {
            bind(null)
        }
        mutableState.value = state.value.copy(
            failure = failure,
            failedOverviewRead = duringOverviewRead && recoverableReadFailure,
            administrationRecovery = administrationRecovery,
            acceptanceRejectedBySession = initialAcceptance && accessRejected,
        )
    }
}
