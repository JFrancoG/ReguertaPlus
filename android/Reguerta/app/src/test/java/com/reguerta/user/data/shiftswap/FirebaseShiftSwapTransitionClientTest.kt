package com.reguerta.user.data.shiftswap

import com.reguerta.user.data.access.AuthenticatedFunctionCaller
import com.reguerta.user.data.access.AuthenticatedFunctionException
import com.reguerta.user.domain.RepositoryErrorKind
import com.reguerta.user.domain.RepositoryException
import com.reguerta.user.domain.shifts.ShiftSwapApplyRejected
import com.reguerta.user.domain.shifts.ShiftSwapApplyRejection
import com.reguerta.user.domain.shifts.ShiftSwapCancellationRejected
import com.reguerta.user.domain.shifts.ShiftSwapCancellationRejection
import com.reguerta.user.domain.shifts.ShiftSwapCreateRejected
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejected
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejection
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FirebaseShiftSwapTransitionClientTest {
    @Test
    fun `create delegates candidate selection and actor identity to backend`() = runBlocking {
        val caller = RecordingShiftSwapFunctionCaller()
        val client = FirebaseShiftSwapTransitionClient(
            functionCaller = caller,
            requestedEnvironment = { "develop" },
        )

        val requestId = client.create(requestedShiftId = "shift_001", reason = "Cambio")

        assertEquals("request_001", requestId)
        assertEquals("transitionShiftSwap", caller.functionName)
        assertEquals("develop", caller.body.string("environment"))
        assertEquals("create", caller.body.string("action"))
        assertEquals("shift_001", caller.body.string("requestedShiftId"))
        assertEquals("Cambio", caller.body.string("reason"))
        assertFalse(caller.body.containsKey("requesterUserId"))
        assertFalse(caller.body.containsKey("candidates"))
        assertFalse(caller.body.containsKey("actorAuthUid"))
    }

    @Test
    fun `response cancel and apply use narrow authenticated transitions`() = runBlocking {
        val caller = RecordingShiftSwapFunctionCaller()
        val client = FirebaseShiftSwapTransitionClient(
            functionCaller = caller,
            requestedEnvironment = { "production" },
        )

        client.respond("request_001", "shift_002", ShiftSwapResponseStatus.AVAILABLE)
        assertEquals(
            mapOf(
                "environment" to "production",
                "action" to "respond",
                "requestId" to "request_001",
                "candidateShiftId" to "shift_002",
                "response" to "available",
            ),
            caller.body.mapValues { (_, value) -> value.jsonPrimitive.content },
        )

        client.cancel("request_001")
        assertEquals(setOf("environment", "action", "requestId"), caller.body.keys)
        assertEquals("cancel", caller.body.string("action"))

        client.apply("request_001", "shift_002")
        assertEquals(setOf("environment", "action", "requestId", "candidateShiftId"), caller.body.keys)
        assertEquals("apply", caller.body.string("action"))
    }

    @Test
    fun `transition rejects a successful http response with the wrong action`() = runBlocking {
        val caller = RecordingShiftSwapFunctionCaller(
            responseOverride = mapOf(
                "ok" to JsonPrimitive(true),
                "environment" to JsonPrimitive("production"),
                "action" to JsonPrimitive("cancel"),
                "requestId" to JsonPrimitive("request_001"),
            ),
        )
        val client = FirebaseShiftSwapTransitionClient(
            functionCaller = caller,
            requestedEnvironment = { "production" },
        )

        try {
            client.respond("request_001", "shift_002", ShiftSwapResponseStatus.AVAILABLE)
            throw AssertionError("Expected RepositoryException")
        } catch (error: RepositoryException) {
            assertEquals(RepositoryErrorKind.INVALID_DATA, error.kind)
        }
    }

    @Test
    fun `create preserves a structured conflict as a definitive rejection`() = runBlocking {
        val rejection = AuthenticatedFunctionException(
            statusCode = 409,
            responseBody = """{"error":{"code":"no_shift_swap_candidates","message":"No eligible candidates"}}""",
        )
        val client = FirebaseShiftSwapTransitionClient(
            functionCaller = RecordingShiftSwapFunctionCaller(failure = rejection),
            requestedEnvironment = { "production" },
        )

        try {
            client.create("shift_001", "Cambio")
            throw AssertionError("Expected a definitive create rejection")
        } catch (error: ShiftSwapCreateRejected) {
            assertEquals("no_shift_swap_candidates", error.code)
            assertEquals(rejection, error.cause)
        }
    }

    @Test
    fun `create preserves uncertainty for an unstructured conflict or transport failure`() = runBlocking {
        val failures = listOf(
            AuthenticatedFunctionException(409, "") to RepositoryErrorKind.UNKNOWN,
            AuthenticatedFunctionException(503, "") to RepositoryErrorKind.UNAVAILABLE,
        )
        for ((failure, kind) in failures) {
            val client = FirebaseShiftSwapTransitionClient(
                functionCaller = RecordingShiftSwapFunctionCaller(failure = failure),
                requestedEnvironment = { "production" },
            )
            try {
                client.create("shift_001", "Cambio")
                throw AssertionError("Expected RepositoryException")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }
    }

    @Test
    fun `create rejects a response for another environment`() = runBlocking {
        val caller = RecordingShiftSwapFunctionCaller(
            responseOverride = mapOf(
                "ok" to JsonPrimitive(true),
                "environment" to JsonPrimitive("develop"),
                "action" to JsonPrimitive("create"),
                "requestId" to JsonPrimitive("request_001"),
            ),
        )
        val client = FirebaseShiftSwapTransitionClient(
            functionCaller = caller,
            requestedEnvironment = { "production" },
        )

        try {
            client.create("shift_001", "Cambio")
            throw AssertionError("Expected RepositoryException")
        } catch (error: RepositoryException) {
            assertEquals(RepositoryErrorKind.INVALID_DATA, error.kind)
        }
    }

    @Test
    fun `cancel only identifies a closed request with the exact structured HTTP 409`() = runBlocking {
        val closedBody = """{"error":{"code":"shift_swap_closed","message":"Shift swap request is already closed"}}"""
        val rejections = mapOf(
            AuthenticatedFunctionException(409, closedBody) to ShiftSwapCancellationRejection.REQUEST_CLOSED,
            AuthenticatedFunctionException(409, """{"error":{"code":"other_conflict"}}""") to ShiftSwapCancellationRejection.REJECTED,
            AuthenticatedFunctionException(422, closedBody) to ShiftSwapCancellationRejection.REJECTED,
        )
        for ((failure, reason) in rejections) {
            val rejected = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
            try {
                rejected.cancel("request_001")
                throw AssertionError("Expected a definitive cancellation rejection")
            } catch (error: ShiftSwapCancellationRejected) {
                assertEquals(reason, error.reason)
                assertEquals(failure, error.cause)
            }
        }

        val uncertain = listOf(
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(409, "shift_swap_closed")) to
                RepositoryErrorKind.UNKNOWN,
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(408, "")) to RepositoryErrorKind.UNAVAILABLE,
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(503, closedBody)) to
                RepositoryErrorKind.UNAVAILABLE,
            RecordingShiftSwapFunctionCaller(responseOverride = mapOf("ok" to JsonPrimitive(true))) to RepositoryErrorKind.INVALID_DATA,
        )
        for ((caller, kind) in uncertain) {
            val client = FirebaseShiftSwapTransitionClient(caller) { "production" }
            try {
                client.cancel("request_001")
                throw AssertionError("Expected an unavailable or unconfirmed response")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }
    }

    @Test
    fun `only an exact structured HTTP 409 identifies a response to a closed request`() = runBlocking {
        val closedBody = """{"error":{"code":"shift_swap_closed"}}"""
        val failure = AuthenticatedFunctionException(409, closedBody)
        for (response in listOf(ShiftSwapResponseStatus.AVAILABLE, ShiftSwapResponseStatus.UNAVAILABLE)) {
            val client = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
            try {
                client.respond("request_001", "shift_001", response)
                throw AssertionError("Expected the closed request rejection")
            } catch (rejection: ShiftSwapResponseRejected) {
                assertEquals(ShiftSwapResponseRejection.REQUEST_CLOSED, rejection.reason)
                assertEquals(failure, rejection.cause)
            }
        }

        val otherFailures = listOf(
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(409, "shift_swap_closed")) to
                RepositoryErrorKind.UNKNOWN,
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(409, """{"error":{"code":"different"}}""")) to
                RepositoryErrorKind.UNKNOWN,
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(408, closedBody)) to
                RepositoryErrorKind.UNAVAILABLE,
            RecordingShiftSwapFunctionCaller(responseOverride = mapOf("ok" to JsonPrimitive(true))) to
                RepositoryErrorKind.INVALID_DATA,
        )
        for ((caller, kind) in otherFailures) {
            val client = FirebaseShiftSwapTransitionClient(caller) { "production" }
            try {
                client.respond("request_001", "shift_001", ShiftSwapResponseStatus.AVAILABLE)
                throw AssertionError("Expected the original repository failure")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }
    }

    @Test
    fun `only an exact structured HTTP 403 identifies an ineligible response candidate`() = runBlocking {
        val ineligible = """{"error":{"code":"invalid_shift_swap_candidate"}}"""
        val failure = AuthenticatedFunctionException(403, ineligible)
        for (status in ShiftSwapResponseStatus.entries) {
            val client = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
            try {
                client.respond("request_001", "shift_001", status)
                throw AssertionError("Expected the ineligible candidate rejection")
            } catch (rejection: ShiftSwapResponseRejected) {
                assertEquals(ShiftSwapResponseRejection.SHIFT_UNAVAILABLE, rejection.reason)
                assertEquals(failure, rejection.cause)
            }
        }

        val unrelatedFailures = listOf(
            AuthenticatedFunctionException(403, "invalid_shift_swap_candidate") to RepositoryErrorKind.PERMISSION_DENIED,
            AuthenticatedFunctionException(403, """{"error":{"code":"permission_denied"}}""") to RepositoryErrorKind.PERMISSION_DENIED,
            AuthenticatedFunctionException(401, ineligible) to RepositoryErrorKind.PERMISSION_DENIED,
            AuthenticatedFunctionException(409, ineligible) to RepositoryErrorKind.UNKNOWN,
        )
        for ((otherFailure, kind) in unrelatedFailures) {
            val client = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = otherFailure)) { "production" }
            try {
                client.respond("request_001", "shift_001", ShiftSwapResponseStatus.AVAILABLE)
                throw AssertionError("Expected the original repository failure")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }

        val otherAction = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
        try {
            otherAction.apply("request_001", "shift_001")
            throw AssertionError("Expected an apply permission failure")
        } catch (error: RepositoryException) {
            assertEquals(RepositoryErrorKind.PERMISSION_DENIED, error.kind)
        }
    }

    @Test
    fun `apply only reports closed on a structured HTTP 409 with the exact code`() = runBlocking {
        val closed = """{"error":{"code":"shift_swap_closed"}}"""
        val failure = AuthenticatedFunctionException(409, closed)
        val client = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
        try {
            client.apply("request_001", "shift_001")
            throw AssertionError("Expected the closed request rejection")
        } catch (rejection: ShiftSwapApplyRejected) {
            assertEquals(ShiftSwapApplyRejection.REQUEST_CLOSED, rejection.reason)
            assertEquals(failure, rejection.cause)
        }

        val unrelated = listOf(
            AuthenticatedFunctionException(409, "shift_swap_closed") to RepositoryErrorKind.UNKNOWN,
            AuthenticatedFunctionException(403, closed) to RepositoryErrorKind.PERMISSION_DENIED,
            AuthenticatedFunctionException(503, closed) to RepositoryErrorKind.UNAVAILABLE,
        )
        for ((otherFailure, kind) in unrelated) {
            val otherClient = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = otherFailure)) { "production" }
            try {
                otherClient.apply("request_001", "shift_001")
                throw AssertionError("Expected the original repository failure")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }
    }

    @Test
    fun `apply only reports an inactive participant on a structured HTTP 409 with the exact code`() = runBlocking {
        val inactive = """{"error":{"code":"shift_swap_participant_inactive"}}"""
        val failure = AuthenticatedFunctionException(409, inactive)
        val client = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
        try {
            client.apply("request_001", "shift_001")
            throw AssertionError("Expected the inactive participant rejection")
        } catch (rejection: ShiftSwapApplyRejected) {
            assertEquals(ShiftSwapApplyRejection.PARTICIPANT_INACTIVE, rejection.reason)
            assertEquals(failure, rejection.cause)
        }
        try {
            client.respond("request_001", "shift_001", ShiftSwapResponseStatus.AVAILABLE)
            throw AssertionError("Expected a generic conflict when responding")
        } catch (error: RepositoryException) {
            assertEquals(RepositoryErrorKind.UNKNOWN, error.kind)
        }

        val unrelated = listOf(
            AuthenticatedFunctionException(409, "shift_swap_participant_inactive") to RepositoryErrorKind.UNKNOWN,
            AuthenticatedFunctionException(403, inactive) to RepositoryErrorKind.PERMISSION_DENIED,
            AuthenticatedFunctionException(503, inactive) to RepositoryErrorKind.UNAVAILABLE,
        )
        for ((otherFailure, kind) in unrelated) {
            val otherClient = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = otherFailure)) { "production" }
            try {
                otherClient.apply("request_001", "shift_001")
                throw AssertionError("Expected the original repository failure")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }
    }

    @Test
    fun `apply only reports a timing rejection on a structured HTTP 409 with the exact code`() = runBlocking {
        val timingErrors = mapOf(
            "shift_swap_candidate_expired" to ShiftSwapApplyRejection.CANDIDATE_EXPIRED,
            "shift_in_past" to ShiftSwapApplyRejection.REQUESTED_SHIFT_PASSED,
        )
        for ((code, expectedReason) in timingErrors) {
            val body = """{"error":{"code":"$code"}}"""
            val failure = AuthenticatedFunctionException(409, body)
            val client = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
            try {
                client.apply("request_001", "shift_001")
                throw AssertionError("Expected the timing rejection")
            } catch (rejection: ShiftSwapApplyRejected) {
                assertEquals(expectedReason, rejection.reason)
                assertEquals(failure, rejection.cause)
            }
            try {
                client.respond("request_001", "shift_001", ShiftSwapResponseStatus.AVAILABLE)
                throw AssertionError("Expected a generic conflict when responding")
            } catch (error: RepositoryException) {
                assertEquals(RepositoryErrorKind.UNKNOWN, error.kind)
            }
            val unrelated = listOf(
                AuthenticatedFunctionException(409, code) to RepositoryErrorKind.UNKNOWN,
                AuthenticatedFunctionException(404, body) to RepositoryErrorKind.NOT_FOUND,
                AuthenticatedFunctionException(503, body) to RepositoryErrorKind.UNAVAILABLE,
            )
            for ((otherFailure, kind) in unrelated) {
                val otherClient = FirebaseShiftSwapTransitionClient(
                    RecordingShiftSwapFunctionCaller(failure = otherFailure),
                ) { "production" }
                try {
                    otherClient.apply("request_001", "shift_001")
                    throw AssertionError("Expected the original repository failure")
                } catch (error: RepositoryException) {
                    assertEquals(kind, error.kind)
                }
            }
        }
    }

    @Test
    fun `only apply with an exact 409 assignment change rejects an unavailable shift`() = runBlocking {
        val assignmentChanged = """{"error":{"code":"shift_assignments_changed"}}"""
        val failure = AuthenticatedFunctionException(409, assignmentChanged)
        val client = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
        try {
            client.apply("request_001", "shift_001")
            throw AssertionError("Expected the unavailable assignment rejection")
        } catch (rejection: ShiftSwapApplyRejected) {
            assertEquals(ShiftSwapApplyRejection.SHIFT_UNAVAILABLE, rejection.reason)
            assertEquals(failure, rejection.cause)
        }
        try {
            client.respond("request_001", "shift_001", ShiftSwapResponseStatus.AVAILABLE)
            throw AssertionError("Expected a generic conflict for respond")
        } catch (error: RepositoryException) {
            assertEquals(RepositoryErrorKind.UNKNOWN, error.kind)
        }

        val unrelatedFailures = listOf(
            AuthenticatedFunctionException(409, "shift_assignments_changed") to RepositoryErrorKind.UNKNOWN,
            AuthenticatedFunctionException(409, """{"error":{"code":"different"}}""") to RepositoryErrorKind.UNKNOWN,
            AuthenticatedFunctionException(403, assignmentChanged) to RepositoryErrorKind.PERMISSION_DENIED,
            AuthenticatedFunctionException(503, assignmentChanged) to RepositoryErrorKind.UNAVAILABLE,
        )
        for ((otherFailure, kind) in unrelatedFailures) {
            val otherClient = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = otherFailure)) { "production" }
            try {
                otherClient.apply("request_001", "shift_001")
                throw AssertionError("Expected the original repository failure")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }
    }

    @Test
    fun `only an exact structured HTTP 409 identifies stale availability when applying`() = runBlocking {
        val staleAvailability = """{"error":{"code":"available_response_required"}}"""
        val failure = AuthenticatedFunctionException(409, staleAvailability)
        val exactClient = FirebaseShiftSwapTransitionClient(RecordingShiftSwapFunctionCaller(failure = failure)) { "production" }
        try {
            exactClient.apply("request_001", "shift_001")
            throw AssertionError("Expected the application to be rejected due to stale availability")
        } catch (rejection: ShiftSwapApplyRejected) {
            assertEquals(ShiftSwapApplyRejection.CANDIDATE_UNAVAILABLE, rejection.reason)
            assertEquals(failure, rejection.cause)
        }
        try {
            exactClient.respond("request_001", "shift_001", ShiftSwapResponseStatus.AVAILABLE)
            throw AssertionError("A response uses the previous conflict mapping")
        } catch (error: RepositoryException) {
            assertEquals(RepositoryErrorKind.UNKNOWN, error.kind)
        }

        val otherFailures = listOf(
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(409, "available_response_required")) to
                RepositoryErrorKind.UNKNOWN,
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(409, """{"error":{"code":"other_conflict"}}""")) to
                RepositoryErrorKind.UNKNOWN,
            RecordingShiftSwapFunctionCaller(failure = AuthenticatedFunctionException(503, staleAvailability)) to
                RepositoryErrorKind.UNAVAILABLE,
            RecordingShiftSwapFunctionCaller(responseOverride = mapOf("ok" to JsonPrimitive(true))) to
                RepositoryErrorKind.INVALID_DATA,
        )
        for ((caller, kind) in otherFailures) {
            val client = FirebaseShiftSwapTransitionClient(caller) { "production" }
            try {
                client.apply("request_001", "shift_001")
                throw AssertionError("Expected the previous repository failure")
            } catch (error: RepositoryException) {
                assertEquals(kind, error.kind)
            }
        }
    }
}

private class RecordingShiftSwapFunctionCaller(
    private val responseOverride: Map<String, JsonElement>? = null,
    private val failure: AuthenticatedFunctionException? = null,
) : AuthenticatedFunctionCaller {
    var functionName: String? = null
    var body: JsonObject = JsonObject(emptyMap())

    override suspend fun post(functionName: String, body: JsonObject): JsonObject {
        this.functionName = functionName
        this.body = body
        if (failure != null) throw failure
        return JsonObject(
            responseOverride ?: mapOf(
                "ok" to JsonPrimitive(true),
                "environment" to (body["environment"] ?: JsonNull),
                "action" to (body["action"] ?: JsonNull),
                "requestId" to JsonPrimitive("request_001"),
            ),
        )
    }
}

private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content
