package com.reguerta.user.presentation.shifts

import com.reguerta.user.R
import com.reguerta.user.domain.RepositoryErrorKind
import com.reguerta.user.domain.RepositoryException
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryCalendarRepository
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftPlanningRequest
import com.reguerta.user.domain.shifts.ShiftPlanningInspectionRepository
import com.reguerta.user.domain.shifts.ShiftPlanningMode
import com.reguerta.user.domain.shifts.ShiftPlanningPreviewReference
import com.reguerta.user.domain.shifts.ShiftPlanningRequestRepository
import com.reguerta.user.domain.shifts.ShiftPlanningRequestIntent
import com.reguerta.user.domain.shifts.ShiftPlanningRequestStatus
import com.reguerta.user.domain.shifts.ShiftPlanningRequestType
import com.reguerta.user.domain.shifts.ShiftRepository
import com.reguerta.user.domain.shifts.ShiftSwapApplyRejected
import com.reguerta.user.domain.shifts.ShiftSwapApplyRejection
import com.reguerta.user.domain.shifts.ShiftSwapCancellationRejected
import com.reguerta.user.domain.shifts.ShiftSwapCancellationRejection
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapCreateRejected
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapRequestRepository
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejected
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejection
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.domain.shifts.ShiftType
import com.reguerta.user.presentation.root.AcknowledgedShiftSwapReadback
import com.reguerta.user.presentation.root.SessionMode
import com.reguerta.user.presentation.root.SessionUiState
import com.reguerta.user.presentation.root.HOME_LOAD_AUTOMATIC_RETRY_DELAY_MILLIS
import com.reguerta.user.presentation.root.ShiftSwapApplication
import com.reguerta.user.presentation.root.ShiftSwapAvailabilityCheck
import com.reguerta.user.presentation.root.ShiftSwapResponseInFlight
import com.reguerta.user.presentation.root.ShiftSwapTarget
import com.reguerta.user.presentation.root.ShiftSwapCreateRejection
import com.reguerta.user.presentation.root.ShiftSwapDraft
import com.reguerta.user.presentation.root.ShiftSwapSubmission
import com.reguerta.user.presentation.root.ShiftSwapSubmissionStatus
import com.reguerta.user.presentation.root.buildDeliveryCalendarOverride
import com.reguerta.user.presentation.root.nextAssignedShift
import com.reguerta.user.presentation.root.swapCandidates
import com.reguerta.user.presentation.root.visibleTo
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class SessionShiftActions(
    private val uiState: MutableStateFlow<SessionUiState>,
    private val scope: CoroutineScope,
    private val shiftRepository: ShiftRepository,
    private val deliveryCalendarRepository: DeliveryCalendarRepository,
    private val shiftPlanningRequestRepository: ShiftPlanningRequestRepository,
    private val shiftPlanningInspectionRepository: ShiftPlanningInspectionRepository? =
        shiftPlanningRequestRepository as? ShiftPlanningInspectionRepository,
    private val shiftSwapRequestRepository: ShiftSwapRequestRepository,
    private val nowMillisProvider: () -> Long,
    private val emitMessage: (Int) -> Unit,
    private val automaticLoadRetryDelayMillis: Long? = HOME_LOAD_AUTOMATIC_RETRY_DELAY_MILLIS,
) {
    init {
        require(automaticLoadRetryDelayMillis == null || automaticLoadRetryDelayMillis > 0L) {
            "Automatic load retry delay must be positive"
        }
    }

    private var nextOperationToken = 0L
    private var activeShiftRefresh: ShiftRefresh? = null
    private var shiftRetryJob: Job? = null
    private var activeCalendarRefresh: ShiftOperation? = null
    private var calendarRetryJob: Job? = null
    private var activeCalendarMutation: ShiftOperation? = null
    private var activePlanningMutation: ShiftOperation? = null
    private var activeSwapUpdate: ShiftOperation? = null
    private var pendingPlanningRequest: PendingPlanningRequest? = null
    private val selectedPlanningRequest = MutableStateFlow<SelectedPlanningRequest?>(null)
    private val acknowledgedSwapTransitions = mutableMapOf<String, PendingAcknowledgedSwapTransition>()
    private var activationRefreshContext: ShiftSessionContext? = null
    private val refreshedActivationRequestIds = mutableSetOf<String>()
    private val reportedPlanningFailureRequestIds = mutableSetOf<String>()

    init {
        observeShiftPlanningRequests()
    }

    private fun observeShiftPlanningRequests() {
        val repository = shiftPlanningInspectionRepository ?: return
        scope.launch {
            combine(
                uiState.map(::adminPlanningContext).distinctUntilChanged(),
                selectedPlanningRequest,
            ) { context, selected ->
                context?.let {
                    PlanningObservationTarget(it, selected?.takeIf { selection -> selection.context == it }?.requestId)
                }
            }.distinctUntilChanged().collectLatest { target ->
                if (activationRefreshContext != target?.context) {
                    activationRefreshContext = target?.context
                    refreshedActivationRequestIds.clear()
                }
                if (target == null) {
                    selectedPlanningRequest.value = null
                    uiState.update {
                        it.copy(
                            activeShiftPlanningPreviewRequestId = null,
                            shiftPlanningObservation = null,
                            shiftPlanningCandidate = null,
                            isLoadingShiftPlanningCandidate = false,
                            isRefreshingShiftsAfterActivation = false,
                            updatedShiftBoardActivationRequestId = null,
                        )
                    }
                    return@collectLatest
                }
                observePlanningTarget(repository, target)
            }
        }
    }

    private suspend fun observePlanningTarget(
        repository: ShiftPlanningInspectionRepository,
        target: PlanningObservationTarget,
    ) {
        val context = target.context
        var retryDelayMillis = automaticLoadRetryDelayMillis
        var reportedFailure = false
        while (isCurrentAdmin(context)) {
            try {
                repository.observeRequest(context.memberId, target.requestId, context.environment).collectLatest { observation ->
                    val activePreviewId = uiState.value.activeShiftPlanningPreviewRequestId
                    if (activePreviewId != null && observation?.id != activePreviewId) return@collectLatest
                    if (observation != null &&
                        (observation.requestedByUserId != context.memberId ||
                            target.requestId?.let { it != observation.id } == true)
                    ) {
                        return@collectLatest
                    }
                    if (!updateIfCurrentAdmin(context) {
                            it.copy(
                                activeShiftPlanningPreviewRequestId = observation?.takeIf { it.isPreviewInProgress }?.id,
                                shiftPlanningObservation = observation,
                                shiftPlanningCandidate = null,
                                isLoadingShiftPlanningCandidate = observation?.candidateReference != null,
                            )
                        }
                    ) {
                        return@collectLatest
                    }
                    val reference = observation?.candidateReference
                    if (reference != null) {
                        val candidate = repository.getStagedCandidate(reference)
                        updateIfCurrentAdmin(context) {
                            if (it.shiftPlanningObservation?.id == observation.id) {
                                it.copy(shiftPlanningCandidate = candidate, isLoadingShiftPlanningCandidate = false)
                            } else {
                                it
                            }
                        }
                    }
                    if (!isCurrentAdmin(context)) return@collectLatest
                    reportedFailure = false
                    retryDelayMillis = automaticLoadRetryDelayMillis
                    if (observation?.status == ShiftPlanningRequestStatus.FAILED &&
                        reportedPlanningFailureRequestIds.add(observation.id)
                    ) {
                        emitMessage(R.string.feedback_shift_planning_failed)
                    }
                    if (observation?.isCompletedActivation == true &&
                        refreshedActivationRequestIds.add(observation.id)
                    ) {
                        refreshShiftsAfterActivation(context)
                    }
                    if (observation != null) {
                        val isPending = observation.status == ShiftPlanningRequestStatus.REQUESTED ||
                            observation.status == ShiftPlanningRequestStatus.PROCESSING
                        if (target.requestId == null && isPending) {
                            selectedPlanningRequest.value = SelectedPlanningRequest(context, observation.id)
                        } else if (target.requestId != null && !isPending) {
                            // The selected operation is finished; discover the next own operation, including activation.
                            selectedPlanningRequest.compareAndSet(
                                SelectedPlanningRequest(context, target.requestId),
                                null,
                            )
                        }
                    }
                }
                return
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                if (!updateIfCurrentAdmin(context) { it.copy(isLoadingShiftPlanningCandidate = false) }) return
                if (!reportedFailure) {
                    emitMessage(R.string.feedback_unable_load_data)
                    reportedFailure = true
                }
                val waitMillis = retryDelayMillis ?: return
                if (failure is RepositoryException &&
                    failure.kind != RepositoryErrorKind.UNAVAILABLE && failure.kind != RepositoryErrorKind.UNKNOWN
                ) {
                    return
                }
                delay(waitMillis)
                retryDelayMillis = (waitMillis * 2).coerceAtMost(30_000L)
            }
        }
    }

    private fun refreshShiftsAfterActivation(context: ShiftSessionContext) {
        if (!isCurrentAdmin(context)) return
        refreshShifts(afterActivation = true)
    }

    private fun adminPlanningContext(state: SessionUiState): ShiftSessionContext? {
        val mode = state.mode as? SessionMode.Authorized ?: return null
        return ShiftSessionContext.from(state, mode).takeIf { mode.member.isAdmin }
    }

    fun refreshShifts(showFailureMessage: Boolean = true) =
        refreshShifts(afterActivation = false, showFailureMessage = showFailureMessage)

    fun refreshShiftBoard(reuseInFlightRead: Boolean = false, retryOnFailure: Boolean = true) {
        val state = uiState.value
        val mode = state.mode as? SessionMode.Authorized ?: return
        val context = ShiftSessionContext.from(state, mode)
        val ongoingRefresh = activeShiftRefresh?.takeIf { it.operation.context == context }
        if (reuseInFlightRead && ongoingRefresh != null) return
        refreshShifts(
            afterActivation = false,
            showFailureMessage = false,
            retryOnFailure = retryOnFailure,
        )
    }

    private fun refreshShifts(
        afterActivation: Boolean,
        showFailureMessage: Boolean = true,
        acknowledgedReadbacks: Map<String, AcknowledgedShiftSwapReadback> = emptyMap(),
        retryOnFailure: Boolean = true,
        closedRequests: Map<String, (ShiftSwapClosedRequestFeedback) -> Unit> = emptyMap(),
    ) {
        shiftRetryJob?.cancel()
        shiftRetryJob = null
        refreshShiftsAttempt(
            retryOnFailure = retryOnFailure,
            showFailureMessage = showFailureMessage,
            afterActivation = afterActivation,
            acknowledgedReadbacks = acknowledgedReadbacks,
            closedRequests = closedRequests,
        )
    }

    private fun refreshShiftsAttempt(
        retryOnFailure: Boolean,
        showFailureMessage: Boolean,
        afterActivation: Boolean = false,
        acknowledgedReadbacks: Map<String, AcknowledgedShiftSwapReadback> = emptyMap(),
        closedRequests: Map<String, (ShiftSwapClosedRequestFeedback) -> Unit> = emptyMap(),
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = ShiftSessionContext.from(initialState, mode)
        pruneAcknowledgedSwapTransitions(
            context = context,
            acknowledgedRequestIds = initialState.acknowledgedShiftSwapRequestIds,
        )
        val activationId = initialState.shiftPlanningObservation?.takeIf {
            mode.member.isAdmin && it.requestedByUserId == context.memberId && it.isCompletedActivation
        }?.id
        val refreshesActivation = afterActivation ||
            (activationId != null && activationId != initialState.updatedShiftBoardActivationRequestId) ||
            (activeShiftRefresh?.operation?.context == context && initialState.isRefreshingShiftsAfterActivation)
        val previousRefresh = activeShiftRefresh?.takeIf { it.operation.context == context }
        val activeReadbacks = previousRefresh?.acknowledgedReadbacks.orEmpty()
        val currentReadbacks = (initialState.shiftSwapReadbackFailures + activeReadbacks + acknowledgedReadbacks)
            .filterKeys { it in initialState.acknowledgedShiftSwapRequestIds }
        val refresh = ShiftRefresh(
            operation = nextOperation(context),
            acknowledgedReadbacks = currentReadbacks,
            closedRequests = previousRefresh?.closedRequests.orEmpty() + closedRequests,
        ).also { activeShiftRefresh = it }
        if (!updateIfCurrent(context) {
                it.copy(isLoadingShifts = true, isRefreshingShiftsAfterActivation = refreshesActivation)
            }
        ) {
            activeShiftRefresh = null
            return
        }
        scope.launch {
            try {
                val shifts = shiftRepository.getAllShifts()
                val requests = shiftSwapRequestRepository.getAllShiftSwapRequests()
                currentCoroutineContext().ensureActive()
                if (activeShiftRefresh != refresh) return@launch
                activeShiftRefresh = null
                val reflectedAcknowledgements = reflectedAcknowledgementIds(
                    context = context,
                    acknowledgedRequestIds = uiState.value.acknowledgedShiftSwapRequestIds,
                    requests = requests,
                )
                val reflectedCreateAcknowledgements = reflectedShiftSwapCreateAcknowledgementIds(
                    context = context,
                    acknowledgedCreates = uiState.value.acknowledgedShiftSwapCreates,
                    requests = requests,
                )
                val didPublish = updateIfCurrent(context) {
                    val updatedActivationId = if (isCurrentAdmin(context, it)) activationId else null
                    it.copy(
                        shiftsFeed = shifts,
                        shiftSwapRequests = requests.visibleTo(context.memberId),
                        acknowledgedShiftSwapRequestIds =
                            it.acknowledgedShiftSwapRequestIds - reflectedAcknowledgements,
                        acknowledgedShiftSwapCreates =
                            it.acknowledgedShiftSwapCreates - reflectedCreateAcknowledgements,
                        shiftSwapReadbackFailures =
                            it.shiftSwapReadbackFailures - reflectedAcknowledgements,
                        pendingShiftSwapAvailabilityChecks = it.pendingShiftSwapAvailabilityChecks.filterNotTo(mutableSetOf()) { check ->
                            requests.any(check::isResolvedBy)
                        },
                        pendingShiftSwapApplicationChecks = it.pendingShiftSwapApplicationChecks.filterNotTo(mutableSetOf()) { requestId ->
                            requests.any { request -> request.id == requestId && request.status != ShiftSwapRequestStatus.OPEN }
                        },
                        nextDeliveryShift = shifts.nextAssignedShift(
                            memberId = context.memberId,
                            type = ShiftType.DELIVERY,
                            nowMillis = nowMillisProvider(),
                        ),
                        nextMarketShift = shifts.nextAssignedShift(
                            memberId = context.memberId,
                            type = ShiftType.MARKET,
                            nowMillis = nowMillisProvider(),
                        ),
                        isLoadingShifts = false,
                        hasShiftsLoadFailure = false,
                        isRefreshingShiftsAfterActivation = false,
                        updatedShiftBoardActivationRequestId = updatedActivationId ?: it.updatedShiftBoardActivationRequestId,
                    )
                }
                if (didPublish) {
                    reflectedAcknowledgements.forEach(acknowledgedSwapTransitions::remove)
                    refresh.publishClosedRequests(requests)
                }
            } catch (cancellation: CancellationException) {
                finishShiftRefresh(refresh)
                throw cancellation
            } catch (_: Exception) {
                val failed = currentCoroutineContext().isActive
                if (!finishShiftRefresh(refresh, failed) || !failed) return@launch
                refresh.publishClosedRequests(emptyList())
                val showGlobalFailure = showFailureMessage && refresh.closedRequests.isEmpty()
                if (retryOnFailure && scheduleShiftRetry(context, showGlobalFailure, refresh.acknowledgedReadbacks)) return@launch
                val state = uiState.value
                if (showGlobalFailure && isCurrent(context, state) && state.shiftSwapReadbackFailures.isEmpty()) {
                    emitMessage(R.string.feedback_unable_load_data)
                }
            }
        }
    }

    fun refreshDeliveryCalendar(onReadFailure: ((Long) -> Boolean)? = null) {
        calendarRetryJob?.cancel()
        calendarRetryJob = null
        refreshDeliveryCalendarAttempt(retryOnFailure = true, onReadFailure = onReadFailure)
    }

    private fun refreshDeliveryCalendarAttempt(retryOnFailure: Boolean, onReadFailure: ((Long) -> Boolean)?) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        if (!mode.member.isAdmin) return
        val context = ShiftSessionContext.from(initialState, mode)
        val operation = nextOperation(context).also { activeCalendarRefresh = it }
        if (!updateIfCurrent(context) {
                it.copy(isLoadingDeliveryCalendar = true, deliveryCalendarReadRevision = operation.token)
            }
        ) {
            activeCalendarRefresh = null
            return
        }
        scope.launch {
            try {
                val defaultDay = deliveryCalendarRepository.getDefaultDeliveryDayOfWeek()
                val overrides = deliveryCalendarRepository.getAllOverrides()
                if (activeCalendarRefresh != operation) return@launch
                activeCalendarRefresh = null
                updateIfCurrent(context) {
                    it.copy(
                        defaultDeliveryDayOfWeek = defaultDay,
                        deliveryCalendarOverrides = overrides,
                        isLoadingDeliveryCalendar = false,
                    )
                }
            } catch (cancellation: CancellationException) {
                finishCalendarRefresh(operation)
                throw cancellation
            } catch (_: Exception) {
                if (!finishCalendarRefresh(operation)) return@launch
                if (retryOnFailure && scheduleCalendarRetry(context, onReadFailure)) return@launch
                if (isCurrent(context) && onReadFailure?.invoke(operation.token) != true) {
                    emitMessage(R.string.feedback_unable_load_data)
                }
            }
        }
    }

    private fun scheduleShiftRetry(
        context: ShiftSessionContext,
        showFailureMessage: Boolean,
        acknowledgedReadbacks: Map<String, AcknowledgedShiftSwapReadback>,
    ): Boolean {
        val retryDelayMillis = automaticLoadRetryDelayMillis ?: return false
        lateinit var retryJob: Job
        retryJob = scope.launch(start = CoroutineStart.LAZY) {
            delay(retryDelayMillis)
            if (shiftRetryJob !== retryJob) return@launch
            shiftRetryJob = null
            if (!isCurrent(context)) return@launch
            refreshShiftsAttempt(
                retryOnFailure = false,
                showFailureMessage = showFailureMessage,
                acknowledgedReadbacks = acknowledgedReadbacks,
            )
        }
        shiftRetryJob?.cancel()
        shiftRetryJob = retryJob
        retryJob.start()
        return true
    }

    private fun scheduleCalendarRetry(context: ShiftSessionContext, onReadFailure: ((Long) -> Boolean)?): Boolean {
        val retryDelayMillis = automaticLoadRetryDelayMillis ?: return false
        lateinit var retryJob: Job
        retryJob = scope.launch(start = CoroutineStart.LAZY) {
            delay(retryDelayMillis)
            if (calendarRetryJob !== retryJob) return@launch
            calendarRetryJob = null
            if (!isCurrent(context)) return@launch
            refreshDeliveryCalendarAttempt(retryOnFailure = false, onReadFailure = onReadFailure)
        }
        calendarRetryJob?.cancel()
        calendarRetryJob = retryJob
        retryJob.start()
        return true
    }

    fun saveDeliveryCalendarOverride(
        weekKey: String,
        weekday: DeliveryWeekday,
        updatedByUserId: String,
        onSuccess: () -> Unit = {},
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        if (!mode.member.isAdmin || initialState.isSavingDeliveryCalendar) return
        val context = ShiftSessionContext.from(initialState, mode)
        val shouldDeleteOverride = shouldDeleteDeliveryCalendarOverride(
            hasExistingOverride = initialState.deliveryCalendarOverrides.any { it.weekKey == weekKey },
            selectedWeekday = weekday,
            defaultWeekday = initialState.defaultDeliveryDayOfWeek,
        )
        val override = if (shouldDeleteOverride) {
            null
        } else {
            buildDeliveryCalendarOverride(
                weekKey = weekKey,
                weekday = weekday,
                updatedByUserId = updatedByUserId,
                updatedAtMillis = nowMillisProvider(),
            ) ?: return
        }
        val operation = nextOperation(context).also { activeCalendarMutation = it }
        if (!updateIfCurrent(context) { it.copy(isSavingDeliveryCalendar = true) }) {
            activeCalendarMutation = null
            return
        }
        scope.launch {
            val persisted = try {
                if (shouldDeleteOverride) {
                    deliveryCalendarRepository.deleteOverride(weekKey)
                    null
                } else {
                    deliveryCalendarRepository.upsertOverride(requireNotNull(override))
                }
            } catch (cancellation: CancellationException) {
                finishCalendarMutation(operation)
                throw cancellation
            } catch (_: Exception) {
                if (finishCalendarMutation(operation)) {
                    emitMessage(R.string.feedback_unable_save_changes)
                }
                return@launch
            }
            if (activeCalendarMutation != operation) return@launch
            activeCalendarMutation = null
            val didApply = updateIfCurrent(context) { state ->
                val updatedOverrides = if (shouldDeleteOverride) {
                    state.deliveryCalendarOverrides.filterNot { it.weekKey == weekKey }
                } else {
                    buildList {
                        addAll(state.deliveryCalendarOverrides.filterNot { it.weekKey == persisted?.weekKey })
                        persisted?.let(::add)
                    }.sortedBy(DeliveryCalendarOverride::weekKey)
                }
                state.copy(
                    deliveryCalendarOverrides = updatedOverrides,
                    isSavingDeliveryCalendar = false,
                )
            }
            if (didApply) {
                onSuccess()
                refreshDeliveryCalendar()
            }
        }
    }

    fun submitShiftPlanningRequest(
        deliveryTargetSeasonStartYear: Int,
        marketTargetSeasonStartYear: Int,
        onSuccess: () -> Unit = {},
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        if (!mode.member.isAdmin || initialState.blocksPlanningMutation) return
        val context = ShiftSessionContext.from(initialState, mode)
        val pending = pendingPlanningRequest
            ?.takeIf {
                it.context == context &&
                    it.request.intent == ShiftPlanningRequestIntent.Preview &&
                    it.request.deliveryTargetSeasonStartYear == deliveryTargetSeasonStartYear &&
                    it.request.marketTargetSeasonStartYear == marketTargetSeasonStartYear
            }
            ?: UUID.randomUUID().toString().let { requestId ->
                PendingPlanningRequest(
                    context = context,
                    request = ShiftPlanningRequest(
                        id = requestId,
                        bundleId = "$requestId-bundle",
                        requestedByUserId = context.memberId,
                        requestedAtMillis = nowMillisProvider(),
                        deliveryTargetSeasonStartYear = deliveryTargetSeasonStartYear,
                        marketTargetSeasonStartYear = marketTargetSeasonStartYear,
                    ),
                )
            }.also { pendingPlanningRequest = it }
        submitPlanningRequest(pending, onSuccess)
    }

    fun stageLatestShiftPlanningPreview(onSuccess: () -> Unit = {}) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        if (!mode.member.isAdmin || initialState.blocksPlanningMutation) return
        val context = ShiftSessionContext.from(initialState, mode)
        val observation = initialState.shiftPlanningObservation ?: return
        val summary = observation.completedSummary ?: return
        if (
            observation.mode != ShiftPlanningMode.PREVIEW ||
            observation.status != ShiftPlanningRequestStatus.COMPLETED ||
            observation.requestedByUserId != context.memberId ||
            summary.delivery.targetSeasonStartYear !in 2000..9998 ||
            summary.market.targetSeasonStartYear !in 2000..9998
        ) {
            return
        }
        val preview = ShiftPlanningPreviewReference(
            sourceRequestId = observation.id,
            bundleRevision = summary.bundleRevision,
            bundleDigest = summary.bundleDigest,
        )
        val intent = ShiftPlanningRequestIntent.Stage(preview)
        val pending = pendingPlanningRequest
            ?.takeIf { it.context == context && it.request.intent == intent }
            ?: PendingPlanningRequest(
                context = context,
                request = ShiftPlanningRequest(
                    id = UUID.randomUUID().toString(),
                    bundleId = observation.bundleId,
                    requestedByUserId = context.memberId,
                    requestedAtMillis = nowMillisProvider(),
                    deliveryTargetSeasonStartYear = summary.delivery.targetSeasonStartYear,
                    marketTargetSeasonStartYear = summary.market.targetSeasonStartYear,
                    intent = intent,
                ),
            ).also { pendingPlanningRequest = it }
        submitPlanningRequest(pending, onSuccess)
    }

    private fun submitPlanningRequest(pending: PendingPlanningRequest, onSuccess: () -> Unit) {
        val context = pending.context
        var didStart = false
        if (!updateIfCurrentAdmin(context) { state ->
                didStart = !state.blocksPlanningMutation
                if (didStart) state.copy(isSubmittingShiftPlanningRequest = true) else state
            } || !didStart
        ) return
        val operation = nextOperation(context).also { activePlanningMutation = it }
        scope.launch {
            try {
                shiftPlanningRequestRepository.submitShiftPlanningRequest(pending.request)
            } catch (cancellation: CancellationException) {
                finishPlanningMutation(operation)
                throw cancellation
            } catch (_: Exception) {
                if (finishPlanningMutation(operation)) {
                    emitMessage(R.string.feedback_unable_save_changes)
                }
                return@launch
            }
            if (activePlanningMutation != operation) return@launch
            activePlanningMutation = null
            if (pendingPlanningRequest == pending) pendingPlanningRequest = null
            if (updateIfCurrentAdmin(context) { state ->
                    val observation = state.shiftPlanningObservation
                    val keepsPreviewActive =
                        pending.request.intent == ShiftPlanningRequestIntent.Preview &&
                            shiftPlanningInspectionRepository != null &&
                            (observation?.id != pending.request.id || observation.isPreviewInProgress)
                    state.copy(
                        isSubmittingShiftPlanningRequest = false,
                        activeShiftPlanningPreviewRequestId =
                            if (keepsPreviewActive) pending.request.id else state.activeShiftPlanningPreviewRequestId,
                    )
                }
            ) {
                if (pending.request.intent == ShiftPlanningRequestIntent.Preview ||
                    uiState.value.activeShiftPlanningPreviewRequestId == null
                ) {
                    selectedPlanningRequest.value = SelectedPlanningRequest(context, pending.request.id)
                }
                onSuccess()
            }
        }
    }

    fun saveShiftSwapRequest(onSuccess: () -> Unit = {}) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        if (initialState.isSavingShiftSwapRequest || initialState.shiftSwapCreateRejection != null) return
        val context = ShiftSessionContext.from(initialState, mode)
        val draft = initialState.shiftSwapDraft
        val editorRevision = initialState.shiftSwapEditorRevision
        fun hasCurrentDraft(state: SessionUiState): Boolean =
            state.shiftSwapEditorRevision == editorRevision && state.shiftSwapDraft == draft

        if (draft.shiftId.isBlank() || draft.shiftId in initialState.shiftSwapSubmissions) return
        val blockedShiftIds = initialState.shiftSwapRequests.blockedShiftSwapRequestShiftIds(
            currentMemberId = context.memberId,
            acknowledgedCreates = initialState.acknowledgedShiftSwapCreates,
        )
        if (draft.shiftId in blockedShiftIds) return
        val shift = initialState.shiftsFeed.firstOrNull { it.id == draft.shiftId } ?: return
        val nowMillis = initialState.nowOverrideMillis ?: nowMillisProvider()
        if (shift.hasStarted(initialState.deliveryCalendarOverrides, nowMillis)) return
        val candidates = shift.swapCandidates(
            allShifts = initialState.shiftsFeed,
            requesterUserId = context.memberId,
            nowMillis = nowMillis,
        )
        if (candidates.isEmpty()) {
            val rejection = ShiftSwapCreateRejection(nextOperation(context).token, ShiftSwapCreateRejected.NO_CANDIDATES)
            updateIfCurrent(context) { state ->
                if (hasCurrentDraft(state) && state.shiftSwapCreateRejection == null) {
                    state.copy(shiftSwapCreateRejection = rejection)
                } else {
                    state
                }
            }
            return
        }
        val submission = ShiftSwapSubmission(
            receiptId = nextOperation(context).token,
            draft = draft,
            status = ShiftSwapSubmissionStatus.SENDING,
        )
        val didStart = updateIfCurrent(context) { state ->
            if (state.isSavingShiftSwapRequest || state.shiftSwapCreateRejection != null ||
                draft.shiftId in state.shiftSwapSubmissions || !hasCurrentDraft(state)
            ) {
                state
            } else {
                state.copy(shiftSwapSubmissions = state.shiftSwapSubmissions + (draft.shiftId to submission))
            }
        }
        if (!didStart || uiState.value.shiftSwapSubmissions[draft.shiftId] != submission) return
        scope.launch {
            if (!ownsSwapSubmission(context, submission)) return@launch
            val currentState = uiState.value
            val currentShift = currentState.shiftsFeed.firstOrNull { it.id == draft.shiftId } ?: shift
            val sendNowMillis = currentState.nowOverrideMillis ?: nowMillisProvider()
            if (currentShift.hasStarted(currentState.deliveryCalendarOverrides, sendNowMillis)) {
                updateSwapSubmission(context, submission) { state ->
                    state.copy(shiftSwapSubmissions = state.shiftSwapSubmissions - draft.shiftId)
                }
                return@launch
            }
            val requestId = try {
                val id = shiftSwapRequestRepository.createShiftSwapRequest(
                    requestedShiftId = shift.id,
                    reason = draft.reason,
                )
                currentCoroutineContext().ensureActive()
                id.takeIf(String::isNotBlank)
                    ?: throw RepositoryException(RepositoryErrorKind.INVALID_DATA, "shiftSwapRequests.transition")
            } catch (cancellation: CancellationException) {
                setSwapSubmissionStatus(context, submission, ShiftSwapSubmissionStatus.UNCONFIRMED)
                throw cancellation
            } catch (error: Exception) {
                if (error.hasUnconfirmedSwapCreateOutcome()) {
                    setSwapSubmissionStatus(context, submission, ShiftSwapSubmissionStatus.UNCONFIRMED)
                } else {
                    val code = (error as? ShiftSwapCreateRejected)?.code
                    updateSwapSubmission(context, submission) { state ->
                        state.copy(
                            shiftSwapSubmissions = state.shiftSwapSubmissions - draft.shiftId,
                            shiftSwapCreateRejection = if (hasCurrentDraft(state)) {
                                ShiftSwapCreateRejection(submission.receiptId, code)
                            } else {
                                state.shiftSwapCreateRejection
                            },
                        )
                    }
                }
                return@launch
            }
            val shouldNavigate = hasCurrentDraft(uiState.value)
            val didAcknowledge = updateSwapSubmission(context, submission) { state ->
                state.copy(
                    acknowledgedShiftSwapCreates = state.acknowledgedShiftSwapCreates + (requestId to shift.id),
                    shiftSwapSubmissions = state.shiftSwapSubmissions - draft.shiftId,
                    shiftSwapDraft = if (hasCurrentDraft(state)) ShiftSwapDraft() else state.shiftSwapDraft,
                )
            }
            if (didAcknowledge) {
                if (shouldNavigate) onSuccess()
                refreshShifts()
            }
        }
    }

    fun checkShiftSwapSubmission(shiftId: String, receiptId: Long) {
        val state = uiState.value
        val mode = state.mode as? SessionMode.Authorized ?: return
        if (state.shiftSwapDraft.shiftId != shiftId) return
        val submission = state.shiftSwapSubmissions[shiftId] ?: return
        if (submission.receiptId != receiptId || submission.status == ShiftSwapSubmissionStatus.SENDING ||
            submission.status == ShiftSwapSubmissionStatus.CHECKING
        ) return
        val context = ShiftSessionContext.from(state, mode)
        val checking = submission.copy(status = ShiftSwapSubmissionStatus.CHECKING)
        if (!setSwapSubmissionStatus(context, submission, checking.status)) return
        scope.launch {
            if (!ownsSwapSubmission(context, checking)) return@launch
            val result = try {
                val requests = shiftSwapRequestRepository.getAllShiftSwapRequests()
                currentCoroutineContext().ensureActive()
                if (requests.any { request ->
                        request.status == ShiftSwapRequestStatus.OPEN &&
                            request.requesterUserId == context.memberId && request.requestedShiftId == shiftId
                    }
                ) {
                    ShiftSwapSubmissionStatus.FOUND
                } else {
                    ShiftSwapSubmissionStatus.NOT_FOUND
                }
            } catch (cancellation: CancellationException) {
                setSwapSubmissionStatus(context, checking, submission.status)
                throw cancellation
            } catch (_: Exception) {
                ShiftSwapSubmissionStatus.CHECK_FAILED
            }
            setSwapSubmissionStatus(context, checking, result)
        }
    }

    private fun Exception.hasUnconfirmedSwapCreateOutcome(): Boolean = when (this) {
        is ShiftSwapCreateRejected -> false
        is RepositoryException -> kind == RepositoryErrorKind.UNAVAILABLE ||
            kind == RepositoryErrorKind.INVALID_DATA || kind == RepositoryErrorKind.UNKNOWN
        else -> true
    }

    private fun setSwapSubmissionStatus(
        context: ShiftSessionContext,
        submission: ShiftSwapSubmission,
        status: ShiftSwapSubmissionStatus,
    ): Boolean = updateSwapSubmission(context, submission) { state ->
        state.copy(
            shiftSwapSubmissions = state.shiftSwapSubmissions +
                (submission.draft.shiftId to submission.copy(status = status)),
        )
    }

    private fun ownsSwapSubmission(context: ShiftSessionContext, submission: ShiftSwapSubmission): Boolean {
        val state = uiState.value
        return isCurrent(context, state) && state.shiftSwapSubmissions[submission.draft.shiftId] == submission
    }

    private fun updateSwapSubmission(
        context: ShiftSessionContext,
        submission: ShiftSwapSubmission,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        var ownsSubmission = false
        val didUpdate = updateIfCurrent(context) { state ->
            ownsSubmission = state.shiftSwapSubmissions[submission.draft.shiftId] == submission
            if (ownsSubmission) transform(state) else state
        }
        return didUpdate && ownsSubmission
    }

    fun acceptShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        onResponseRejected: ((ShiftSwapResponseRejection) -> Unit)? = null,
        onUnconfirmed: ((ShiftSwapAvailabilityCheck) -> Unit)? = null,
        onAcknowledged: () -> Unit = {},
    ) {
        respondToShiftSwapRequest(
            requestId = requestId,
            candidateShiftId = candidateShiftId,
            responseStatus = ShiftSwapResponseStatus.AVAILABLE,
            onAcknowledged = onAcknowledged,
            onResponseRejected = onResponseRejected,
            onAvailabilityUnconfirmed = onUnconfirmed,
        )
    }

    fun rejectShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        onResponseRejected: ((ShiftSwapResponseRejection) -> Unit)? = null,
        onUnconfirmed: ((ShiftSwapAvailabilityCheck) -> Unit)? = null,
    ) {
        respondToShiftSwapRequest(
            requestId = requestId,
            candidateShiftId = candidateShiftId,
            responseStatus = ShiftSwapResponseStatus.UNAVAILABLE,
            onResponseRejected = onResponseRejected,
            onAvailabilityUnconfirmed = onUnconfirmed,
        )
    }

    fun cancelShiftSwapRequest(requestId: String, onFailure: ((ShiftSwapCancellationFailure) -> Unit)? = null) {
        updateShiftSwapRequest(
            requestId = requestId,
            acknowledgedEffect = AcknowledgedSwapEffect.Cancelled,
            onCancellationFailure = onFailure,
        ) { request ->
            shiftSwapRequestRepository.cancelShiftSwapRequest(request.id)
        }
    }

    fun confirmShiftSwapRequest(
        requestId: String,
        candidate: ShiftSwapCandidate,
        onUnconfirmed: (() -> Unit)? = null,
        onApplyFeedback: ((ShiftSwapApplyFeedback) -> Unit)? = null,
    ) {
        val state = uiState.value
        val mode = state.mode as? SessionMode.Authorized ?: return
        val request = state.shiftSwapRequests.firstOrNull { it.id == requestId } ?: return
        if (request.requesterUserId != mode.member.id ||
            state.blocksShiftSwapUpdate(requestId) ||
            requestId in state.pendingShiftSwapApplicationChecks ||
            request.status != ShiftSwapRequestStatus.OPEN ||
            candidate !in request.candidates ||
            request.responses.none { response ->
                response.userId == candidate.userId && response.shiftId == candidate.shiftId &&
                    response.status == ShiftSwapResponseStatus.AVAILABLE
            } ||
            !request.canApplyShiftSwap(candidate, state.shiftsFeed, state.ineligibleShiftSwapTargets)
        ) return
        val nowMillis = nowMillisProvider()
        val localRejection = state.requestedShiftRejection(request, state.nowOverrideMillis ?: nowMillis)
            ?: if (request.isOfferedShiftExpired(candidate, state.shiftsFeed, nowMillis)) {
                ShiftSwapTarget.Offer(requestId, candidate) to
                    ShiftSwapApplyFeedback.CandidateExpired(request.applicationShiftType(candidate, state.shiftsFeed))
            } else null
        if (localRejection != null) {
            val (target, feedback) = localRejection
            val context = ShiftSessionContext.from(state, mode)
            val isOwned = if (target == null) isCurrent(context) else updateIfCurrent(context) {
                it.copy(ineligibleShiftSwapTargets = it.ineligibleShiftSwapTargets + target)
            }
            if (isOwned) {
                onApplyFeedback?.invoke(feedback)
                if (target != null) refreshShiftBoard(retryOnFailure = false)
            }
            return
        }
        updateShiftSwapRequest(
            requestId = requestId,
            acknowledgedEffect = AcknowledgedSwapEffect.Applied(candidate),
            onApplicationUnconfirmed = onUnconfirmed,
            onApplyFeedback = onApplyFeedback,
        ) { currentRequest ->
            shiftSwapRequestRepository.applyShiftSwapRequest(
                requestId = currentRequest.id,
                candidateShiftId = candidate.shiftId,
            )
        }
    }

    private fun SessionUiState.requestedShiftRejection(
        request: ShiftSwapRequest,
        nowMillis: Long = nowOverrideMillis ?: nowMillisProvider(),
        fallbackShifts: List<ShiftAssignment> = emptyList(),
    ): Pair<ShiftSwapTarget?, ShiftSwapApplyFeedback>? {
        val shift = shiftsFeed.firstOrNull { it.id == request.requestedShiftId }
            ?: fallbackShifts.firstOrNull { it.id == request.requestedShiftId }
            ?: return null
        return when {
            shift.dateMillis < nowMillis ->
                ShiftSwapTarget.PassedRequestedShift(request.id) to ShiftSwapApplyFeedback.RequestedShiftPassed
            shift.hasStarted(deliveryCalendarOverrides, nowMillis) -> null to ShiftSwapApplyFeedback.RequestedShiftPassed
            else -> null
        }
    }

    private fun updateShiftSwapRequest(
        requestId: String,
        acknowledgedEffect: AcknowledgedSwapEffect,
        onAcknowledged: (() -> Unit)? = null,
        onCancellationFailure: ((ShiftSwapCancellationFailure) -> Unit)? = null,
        onResponseRejected: ((ShiftSwapResponseRejection) -> Unit)? = null,
        onAvailabilityUnconfirmed: ((ShiftSwapAvailabilityCheck) -> Unit)? = null,
        onApplyFeedback: ((ShiftSwapApplyFeedback) -> Unit)? = null,
        onApplicationUnconfirmed: (() -> Unit)? = null,
        transition: suspend (ShiftSwapRequest) -> Unit,
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        if (initialState.blocksShiftSwapUpdate(requestId)) return
        val context = ShiftSessionContext.from(initialState, mode)
        val request = initialState.shiftSwapRequests.firstOrNull { it.id == requestId } ?: return
        val operation = nextOperation(context).also { activeSwapUpdate = it }
        val cancellingRequestId = requestId.takeIf { acknowledgedEffect == AcknowledgedSwapEffect.Cancelled }
        val confirmingApplication = (acknowledgedEffect as? AcknowledgedSwapEffect.Applied)?.let {
            ShiftSwapApplication(requestId, it.candidate)
        }
        val sendingResponse = (acknowledgedEffect as? AcknowledgedSwapEffect.Responded)?.let {
            ShiftSwapResponseInFlight(requestId, it.candidate, it.status)
        }
        val enteredUpdate = updateIfCurrent(context) {
            it.copy(
                isUpdatingShiftSwapRequest = true,
                cancellingShiftSwapRequestId = cancellingRequestId,
                confirmingShiftSwapApplication = confirmingApplication,
                sendingShiftSwapResponse = sendingResponse,
            )
        }
        if (!enteredUpdate) {
            activeSwapUpdate = null
            return
        }
        scope.launch {
            if (activeSwapUpdate != operation || !isCurrent(context)) return@launch
            try {
                if (sendingResponse != null &&
                    uiState.value.hasShiftSwapResponseExpired(request, sendingResponse.candidate, initialState.shiftsFeed)
                ) {
                    finishSwapUpdate(operation)
                    return@launch
                }
                val localApplyRejection = confirmingApplication?.let {
                    uiState.value.requestedShiftRejection(request, fallbackShifts = initialState.shiftsFeed)
                }
                if (localApplyRejection != null) {
                    val (target, feedback) = localApplyRejection
                    if (finishSwapUpdate(operation, ineligibleTarget = target)) {
                        onApplyFeedback?.invoke(feedback)
                        if (target != null) refreshShiftBoard(retryOnFailure = false)
                    }
                    return@launch
                }
                transition(request)
                currentCoroutineContext().ensureActive()
            } catch (cancellation: CancellationException) {
                finishSwapUpdate(operation)
                throw cancellation
            } catch (error: Exception) {
                val stillActive = currentCoroutineContext().isActive
                val couldHaveCommitted = stillActive && error.hasUncertainShiftSwapOutcome()
                val availabilityCheck = if (couldHaveCommitted) acknowledgedEffect.availabilityCheck(requestId) else null
                val applicationCheck = requestId.takeIf {
                    couldHaveCommitted && acknowledgedEffect is AcknowledgedSwapEffect.Applied &&
                        request.requesterUserId == context.memberId
                }
                val responseRejection = (error as? ShiftSwapResponseRejected)?.reason
                val applyRejection = (error as? ShiftSwapApplyRejected)?.reason
                val ineligibleTarget = when {
                    !stillActive -> null
                    acknowledgedEffect is AcknowledgedSwapEffect.Responded &&
                        responseRejection == ShiftSwapResponseRejection.SHIFT_UNAVAILABLE ->
                        ShiftSwapTarget.Offer(requestId, acknowledgedEffect.candidate)
                    acknowledgedEffect is AcknowledgedSwapEffect.Applied &&
                        applyRejection == ShiftSwapApplyRejection.REQUESTED_SHIFT_PASSED ->
                        ShiftSwapTarget.PassedRequestedShift(requestId)
                    acknowledgedEffect is AcknowledgedSwapEffect.Applied &&
                        applyRejection == ShiftSwapApplyRejection.PARTICIPANT_INACTIVE ->
                        ShiftSwapTarget.MemberOnRequest(requestId, acknowledgedEffect.candidate.userId)
                    acknowledgedEffect is AcknowledgedSwapEffect.Applied &&
                        (applyRejection == ShiftSwapApplyRejection.SHIFT_UNAVAILABLE ||
                            applyRejection == ShiftSwapApplyRejection.CANDIDATE_EXPIRED) ->
                        ShiftSwapTarget.Offer(requestId, acknowledgedEffect.candidate)
                    else -> null
                }
                val closedRequestId = requestId.takeIf {
                    stillActive && request.requesterUserId == context.memberId && when (acknowledgedEffect) {
                        AcknowledgedSwapEffect.Cancelled ->
                            (error as? ShiftSwapCancellationRejected)?.reason == ShiftSwapCancellationRejection.REQUEST_CLOSED
                        is AcknowledgedSwapEffect.Applied -> applyRejection == ShiftSwapApplyRejection.REQUEST_CLOSED
                        else -> false
                    }
                }
                if (!finishSwapUpdate(operation, availabilityCheck, applicationCheck, ineligibleTarget, closedRequestId) ||
                    !stillActive
                ) return@launch
                if (closedRequestId != null) {
                    val report: ((ShiftSwapClosedRequestFeedback) -> Unit)? = when (acknowledgedEffect) {
                        AcknowledgedSwapEffect.Cancelled -> onCancellationFailure
                        is AcknowledgedSwapEffect.Applied -> onApplyFeedback
                        else -> null
                    }
                    refreshShifts(
                        afterActivation = false,
                        showFailureMessage = false,
                        retryOnFailure = false,
                        closedRequests = report?.let { mapOf(closedRequestId to it) }.orEmpty(),
                    )
                } else if (ineligibleTarget != null) {
                    when {
                        responseRejection == ShiftSwapResponseRejection.SHIFT_UNAVAILABLE ->
                            onResponseRejected?.invoke(responseRejection)
                        applyRejection == ShiftSwapApplyRejection.CANDIDATE_EXPIRED && ineligibleTarget is ShiftSwapTarget.Offer -> {
                            val type = request.applicationShiftType(ineligibleTarget.candidate, initialState.shiftsFeed)
                            onApplyFeedback?.invoke(ShiftSwapApplyFeedback.CandidateExpired(type))
                        }
                        ineligibleTarget is ShiftSwapTarget.PassedRequestedShift ->
                            onApplyFeedback?.invoke(ShiftSwapApplyFeedback.RequestedShiftPassed)
                        ineligibleTarget is ShiftSwapTarget.MemberOnRequest ->
                            onApplyFeedback?.invoke(ShiftSwapApplyFeedback.ParticipantUnavailable)
                        else -> onApplyFeedback?.invoke(ShiftSwapApplyFeedback.ShiftUnavailable)
                    }
                    refreshShiftBoard(retryOnFailure = false)
                } else if (availabilityCheck != null || applicationCheck != null) {
                    availabilityCheck?.let { onAvailabilityUnconfirmed?.invoke(it) }
                    if (applicationCheck != null) onApplicationUnconfirmed?.invoke()
                    refreshShiftBoard(retryOnFailure = false)
                } else if (onCancellationFailure != null && request.requesterUserId == context.memberId) {
                    val failure = if (error.isDefinitiveCancellationRejection()) {
                        ShiftSwapCancellationFailure.Rejected
                    } else {
                        ShiftSwapCancellationFailure.Unconfirmed
                    }
                    onCancellationFailure(failure)
                } else if (onResponseRejected != null && responseRejection == ShiftSwapResponseRejection.REQUEST_CLOSED) {
                    onResponseRejected(responseRejection)
                } else if (onApplyFeedback != null && applyRejection == ShiftSwapApplyRejection.CANDIDATE_UNAVAILABLE) {
                    onApplyFeedback(ShiftSwapApplyFeedback.CandidateUnavailable)
                } else {
                    emitMessage(R.string.feedback_shift_swap_update_failed)
                }
                return@launch
            }
            if (activeSwapUpdate != operation) return@launch
            activeSwapUpdate = null
            val didAcknowledge =
                updateIfCurrent(context) {
                    it.copy(
                        acknowledgedShiftSwapRequestIds = it.acknowledgedShiftSwapRequestIds + requestId,
                        isUpdatingShiftSwapRequest = false,
                        cancellingShiftSwapRequestId = null,
                        confirmingShiftSwapApplication = null,
                        sendingShiftSwapResponse = null,
                    )
                }
            if (didAcknowledge) {
                acknowledgedSwapTransitions[requestId] = PendingAcknowledgedSwapTransition(
                    context = context,
                    effect = acknowledgedEffect,
                )
                onAcknowledged?.invoke()
                val readbackKind = when {
                    acknowledgedEffect == AcknowledgedSwapEffect.Cancelled && request.requesterUserId == context.memberId ->
                        AcknowledgedShiftSwapReadback.CANCELLATION
                    acknowledgedEffect is AcknowledgedSwapEffect.Responded ->
                        AcknowledgedShiftSwapReadback.RESPONSE
                    else -> null
                }
                refreshShifts(
                    afterActivation = false,
                    showFailureMessage = acknowledgedEffect !is AcknowledgedSwapEffect.Applied,
                    acknowledgedReadbacks = readbackKind?.let { mapOf(requestId to it) }.orEmpty(),
                )
            }
        }
    }

    private fun respondToShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        responseStatus: ShiftSwapResponseStatus,
        onAcknowledged: (() -> Unit)? = null,
        onResponseRejected: ((ShiftSwapResponseRejection) -> Unit)? = null,
        onAvailabilityUnconfirmed: ((ShiftSwapAvailabilityCheck) -> Unit)? = null,
    ) {
        val state = uiState.value
        val mode = state.mode as? SessionMode.Authorized ?: return
        val request = state.shiftSwapRequests.firstOrNull { it.id == requestId } ?: return
        val candidate = request.candidates.firstOrNull {
            it.userId == mode.member.id && it.shiftId == candidateShiftId
        } ?: return
        if (ShiftSwapTarget.Offer(requestId, candidate) in state.ineligibleShiftSwapTargets ||
            state.shiftsFeed.excludesShiftSwapCandidate(candidate) ||
            state.hasShiftSwapResponseExpired(request, candidate)
        ) return
        val check = ShiftSwapAvailabilityCheck(requestId, candidate, responseStatus)
        val hasPendingCheck = state.pendingShiftSwapAvailabilityChecks.any { it.matches(requestId, candidate) }
        if (hasPendingCheck || check.isResolvedBy(request)) return
        updateShiftSwapRequest(
            requestId = requestId,
            acknowledgedEffect = AcknowledgedSwapEffect.Responded(
                candidate = candidate,
                status = responseStatus,
            ),
            onAcknowledged = onAcknowledged,
            onResponseRejected = onResponseRejected,
            onAvailabilityUnconfirmed = onAvailabilityUnconfirmed,
        ) { currentRequest ->
            shiftSwapRequestRepository.respondToShiftSwapRequest(
                requestId = currentRequest.id,
                candidateShiftId = candidate.shiftId,
                response = responseStatus,
            )
        }
    }

    private fun SessionUiState.hasShiftSwapResponseExpired(
        request: ShiftSwapRequest,
        candidate: ShiftSwapCandidate,
        fallbackShifts: List<ShiftAssignment> = emptyList(),
    ): Boolean = shiftsFeed.hasShiftSwapResponseExpired(
        request, candidate, deliveryCalendarOverrides, nowOverrideMillis ?: nowMillisProvider(), fallbackShifts,
    )

    private fun reflectedAcknowledgementIds(
        context: ShiftSessionContext,
        acknowledgedRequestIds: Set<String>,
        requests: List<ShiftSwapRequest>,
    ): Set<String> = acknowledgedRequestIds.filterTo(mutableSetOf()) { requestId ->
        val pending = acknowledgedSwapTransitions[requestId]
        pending?.context == context && pending.effect.isReflectedIn(requests, requestId)
    }

    private fun reflectedShiftSwapCreateAcknowledgementIds(
        context: ShiftSessionContext,
        acknowledgedCreates: Map<String, String>,
        requests: List<ShiftSwapRequest>,
    ): Set<String> = acknowledgedCreates.mapNotNullTo(mutableSetOf()) { (requestId, shiftId) ->
        requestId.takeIf {
            requests.any { request ->
                request.id == requestId &&
                    request.requestedShiftId == shiftId &&
                    request.requesterUserId == context.memberId
            }
        }
    }

    private fun pruneAcknowledgedSwapTransitions(
        context: ShiftSessionContext,
        acknowledgedRequestIds: Set<String>,
    ) {
        acknowledgedSwapTransitions.entries.removeAll { (requestId, pending) ->
            requestId !in acknowledgedRequestIds || pending.context != context
        }
    }

    private fun nextOperation(context: ShiftSessionContext): ShiftOperation =
        ShiftOperation(context = context, token = ++nextOperationToken)

    private fun finishShiftRefresh(refresh: ShiftRefresh, failed: Boolean = false): Boolean {
        if (activeShiftRefresh != refresh) return false
        activeShiftRefresh = null
        return updateIfCurrent(refresh.operation.context) {
            val failedReadbacks = if (failed) {
                refresh.acknowledgedReadbacks.filterKeys { requestId -> requestId in it.acknowledgedShiftSwapRequestIds }
            } else {
                emptyMap()
            }
            it.copy(
                isLoadingShifts = false,
                hasShiftsLoadFailure = failed || it.hasShiftsLoadFailure,
                shiftSwapReadbackFailures =
                    it.shiftSwapReadbackFailures + failedReadbacks,
                isRefreshingShiftsAfterActivation = false,
            )
        }
    }

    private fun finishCalendarRefresh(operation: ShiftOperation): Boolean {
        if (activeCalendarRefresh != operation) return false
        activeCalendarRefresh = null
        return updateIfCurrent(operation.context) { it.copy(isLoadingDeliveryCalendar = false) }
    }

    private fun finishCalendarMutation(operation: ShiftOperation): Boolean {
        if (activeCalendarMutation != operation) return false
        activeCalendarMutation = null
        return updateIfCurrent(operation.context) { it.copy(isSavingDeliveryCalendar = false) }
    }

    private fun finishPlanningMutation(operation: ShiftOperation): Boolean {
        if (activePlanningMutation != operation) return false
        activePlanningMutation = null
        return updateIfCurrent(operation.context) { it.copy(isSubmittingShiftPlanningRequest = false) }
    }

    private fun finishSwapUpdate(
        operation: ShiftOperation,
        availabilityCheck: ShiftSwapAvailabilityCheck? = null,
        applicationCheck: String? = null,
        ineligibleTarget: ShiftSwapTarget? = null,
        closedRequestId: String? = null,
    ): Boolean {
        if (activeSwapUpdate != operation) return false
        activeSwapUpdate = null
        return updateIfCurrent(operation.context) {
            it.copy(
                isUpdatingShiftSwapRequest = false,
                cancellingShiftSwapRequestId = null,
                confirmingShiftSwapApplication = null,
                sendingShiftSwapResponse = null,
                ineligibleShiftSwapTargets = if (ineligibleTarget == null) {
                    it.ineligibleShiftSwapTargets
                } else {
                    it.ineligibleShiftSwapTargets + ineligibleTarget
                },
                closedShiftSwapRequestIds = closedRequestId?.let { id -> it.closedShiftSwapRequestIds + id }
                    ?: it.closedShiftSwapRequestIds,
                pendingShiftSwapAvailabilityChecks = if (availabilityCheck == null) {
                    it.pendingShiftSwapAvailabilityChecks
                } else {
                    it.pendingShiftSwapAvailabilityChecks + availabilityCheck
                },
                pendingShiftSwapApplicationChecks = if (applicationCheck == null) {
                    it.pendingShiftSwapApplicationChecks
                } else {
                    it.pendingShiftSwapApplicationChecks + applicationCheck
                },
            )
        }
    }

    private fun updateIfCurrent(
        context: ShiftSessionContext,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrent(context)) return false
        var didUpdate = false
        uiState.update { state ->
            if (isCurrent(context, state)) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun isCurrent(
        context: ShiftSessionContext,
        state: SessionUiState = uiState.value,
    ): Boolean {
        val mode = state.mode as? SessionMode.Authorized ?: return false
        return state.sessionEpoch == context.epoch &&
            state.sessionEnvironment == context.environment &&
            mode.principal.uid == context.principalUid &&
            mode.member.id == context.memberId
    }

    private fun updateIfCurrentAdmin(
        context: ShiftSessionContext,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentAdmin(context)) return false
        var didUpdate = false
        uiState.update { state ->
            if (isCurrentAdmin(context, state)) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun isCurrentAdmin(
        context: ShiftSessionContext,
        state: SessionUiState = uiState.value,
    ): Boolean = isCurrent(context, state) && (state.mode as? SessionMode.Authorized)?.member?.isAdmin == true
}

private val SessionUiState.blocksPlanningMutation: Boolean
    get() = isSubmittingShiftPlanningRequest || isRefreshingShiftsAfterActivation ||
        activeShiftPlanningPreviewRequestId != null || shiftPlanningObservation?.isPreviewInProgress == true

private fun SessionUiState.blocksShiftSwapUpdate(requestId: String): Boolean =
    isUpdatingShiftSwapRequest ||
        requestId in acknowledgedShiftSwapRequestIds ||
        requestId in closedShiftSwapRequestIds

internal sealed interface ShiftSwapCancellationFailure {
    data object Rejected : ShiftSwapCancellationFailure
    data object Unconfirmed : ShiftSwapCancellationFailure
}

internal sealed interface ShiftSwapApplyFeedback {
    data object CandidateUnavailable : ShiftSwapApplyFeedback
    data object ParticipantUnavailable : ShiftSwapApplyFeedback
    data object ShiftUnavailable : ShiftSwapApplyFeedback
    data class CandidateExpired(val shiftType: ShiftType?) : ShiftSwapApplyFeedback
    data object RequestedShiftPassed : ShiftSwapApplyFeedback
}

internal sealed interface ShiftSwapClosedRequestFeedback : ShiftSwapApplyFeedback, ShiftSwapCancellationFailure {
    data object Unresolved : ShiftSwapClosedRequestFeedback
    data object Cancelled : ShiftSwapClosedRequestFeedback
    data class Applied(val request: ShiftSwapRequest) : ShiftSwapClosedRequestFeedback
}

private fun Exception.hasUncertainShiftSwapOutcome(): Boolean =
    this is RepositoryException && (kind == RepositoryErrorKind.UNAVAILABLE || kind == RepositoryErrorKind.INVALID_DATA)

private fun AcknowledgedSwapEffect.availabilityCheck(requestId: String): ShiftSwapAvailabilityCheck? =
    (this as? AcknowledgedSwapEffect.Responded)?.let { ShiftSwapAvailabilityCheck(requestId, it.candidate, it.status) }

private fun Exception.isDefinitiveCancellationRejection(): Boolean =
    this is ShiftSwapCancellationRejected ||
        this is RepositoryException && (kind == RepositoryErrorKind.PERMISSION_DENIED || kind == RepositoryErrorKind.NOT_FOUND)

private data class ShiftSessionContext(
    val epoch: Long,
    val environment: String?,
    val principalUid: String,
    val memberId: String,
) {
    companion object {
        fun from(state: SessionUiState, mode: SessionMode.Authorized) = ShiftSessionContext(
            epoch = state.sessionEpoch,
            environment = state.sessionEnvironment,
            principalUid = mode.principal.uid,
            memberId = mode.member.id,
        )
    }
}

private data class SelectedPlanningRequest(val context: ShiftSessionContext, val requestId: String)

private data class PlanningObservationTarget(val context: ShiftSessionContext, val requestId: String?)

private data class ShiftOperation(
    val context: ShiftSessionContext,
    val token: Long,
)

private data class ShiftRefresh(
    val operation: ShiftOperation,
    val acknowledgedReadbacks: Map<String, AcknowledgedShiftSwapReadback>,
    val closedRequests: Map<String, (ShiftSwapClosedRequestFeedback) -> Unit>,
) {
    fun publishClosedRequests(requests: List<ShiftSwapRequest>) {
        closedRequests.forEach { (requestId, report) ->
            val request = requests.firstOrNull {
                it.id == requestId && it.requesterUserId == operation.context.memberId
            }
            val feedback = when (request?.status) {
                ShiftSwapRequestStatus.CANCELLED -> ShiftSwapClosedRequestFeedback.Cancelled
                ShiftSwapRequestStatus.APPLIED -> ShiftSwapClosedRequestFeedback.Applied(request)
                else -> ShiftSwapClosedRequestFeedback.Unresolved
            }
            report(feedback)
        }
    }
}

private data class PendingPlanningRequest(
    val context: ShiftSessionContext,
    val request: ShiftPlanningRequest,
)

private data class PendingAcknowledgedSwapTransition(
    val context: ShiftSessionContext,
    val effect: AcknowledgedSwapEffect,
)

private sealed interface AcknowledgedSwapEffect {
    fun isReflectedIn(requests: List<ShiftSwapRequest>, requestId: String): Boolean

    data object Cancelled : AcknowledgedSwapEffect {
        override fun isReflectedIn(requests: List<ShiftSwapRequest>, requestId: String): Boolean =
            requests.any { request ->
                request.id == requestId && request.status == ShiftSwapRequestStatus.CANCELLED
            }
    }

    data class Applied(val candidate: ShiftSwapCandidate) : AcknowledgedSwapEffect {
        override fun isReflectedIn(requests: List<ShiftSwapRequest>, requestId: String): Boolean =
            requests.any { request ->
                request.id == requestId &&
                    request.status == ShiftSwapRequestStatus.APPLIED &&
                    request.selectedCandidateShiftId == candidate.shiftId
            }
    }

    data class Responded(
        val candidate: ShiftSwapCandidate,
        val status: ShiftSwapResponseStatus,
    ) : AcknowledgedSwapEffect {
        override fun isReflectedIn(requests: List<ShiftSwapRequest>, requestId: String): Boolean =
            requests.firstOrNull { request -> request.id == requestId }
                ?.responses
                ?.any { response ->
                    response.userId == candidate.userId &&
                        response.shiftId == candidate.shiftId &&
                        response.status == status
                } == true
    }
}

internal fun shouldDeleteDeliveryCalendarOverride(
    hasExistingOverride: Boolean,
    selectedWeekday: DeliveryWeekday,
    defaultWeekday: DeliveryWeekday?,
): Boolean = hasExistingOverride && selectedWeekday == defaultWeekday
