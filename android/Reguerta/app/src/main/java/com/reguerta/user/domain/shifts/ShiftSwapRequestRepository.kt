package com.reguerta.user.domain.shifts

class ShiftSwapCreateRejected(
    val code: String? = null,
    cause: Throwable? = null,
) : Exception("Shift swap create was rejected", cause) {
    companion object {
        const val NO_CANDIDATES = "no_shift_swap_candidates"
    }
}

internal enum class ShiftSwapCancellationRejection { REJECTED, REQUEST_CLOSED }

internal class ShiftSwapCancellationRejected(val reason: ShiftSwapCancellationRejection, cause: Throwable) :
    Exception("Shift swap cancellation was rejected", cause)

internal enum class ShiftSwapResponseRejection { REQUEST_CLOSED, SHIFT_UNAVAILABLE }

internal class ShiftSwapResponseRejected(val reason: ShiftSwapResponseRejection, cause: Throwable) :
    Exception("Shift swap response was rejected", cause)

internal enum class ShiftSwapApplyRejection {
    CANDIDATE_UNAVAILABLE,
    SHIFT_UNAVAILABLE,
    REQUEST_CLOSED,
    REQUESTED_SHIFT_PASSED,
    CANDIDATE_EXPIRED,
    PARTICIPANT_INACTIVE,
}

internal class ShiftSwapApplyRejected(val reason: ShiftSwapApplyRejection, cause: Throwable) :
    Exception("Shift swap could not be applied", cause)

interface ShiftSwapRequestRepository {
    suspend fun getAllShiftSwapRequests(): List<ShiftSwapRequest>

    suspend fun createShiftSwapRequest(requestedShiftId: String, reason: String): String

    suspend fun respondToShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        response: ShiftSwapResponseStatus,
    )

    suspend fun cancelShiftSwapRequest(requestId: String)

    suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String)
}
