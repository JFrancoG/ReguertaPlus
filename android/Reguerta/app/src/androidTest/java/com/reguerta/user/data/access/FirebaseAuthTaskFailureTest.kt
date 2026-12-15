package com.reguerta.user.data.access

import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.reguerta.user.domain.access.AuthSignInFailureReason
import com.reguerta.user.domain.access.AuthSignInResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FirebaseAuthTaskFailureTest {
    @Test
    fun classifiesFirebaseFailuresFromPlayServicesTasksWithoutSigningOut() = runBlocking {
        val cases = listOf(
            FirebaseNetworkException("unavailable") to AuthSignInFailureReason.NETWORK,
            FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "rejected") to
                AuthSignInFailureReason.INVALID_CREDENTIALS,
            FirebaseTooManyRequestsException("limited") to AuthSignInFailureReason.TOO_MANY_REQUESTS,
            IllegalStateException("other") to AuthSignInFailureReason.UNKNOWN,
        )
        for ((failure, reason) in cases) {
            val gateway = RejectedAuthTaskGateway(failure)
            val provider = FirebaseAuthSessionProvider(gateway)
            assertEquals(AuthSignInResult.Failure(reason), provider.signIn("fixture@example.test", "fixture"))
            assertEquals(1, gateway.signInCalls)
            assertEquals(0, gateway.signUpCalls)
            assertEquals(0, gateway.signOutCalls)
        }
    }

    @Test
    fun classifiesRegistrationTaskFailuresWithoutSigningOut() = runBlocking {
        val cases = listOf(
            FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "rejected") to
                AuthSignInFailureReason.EMAIL_ALREADY_IN_USE,
            IllegalStateException("other") to AuthSignInFailureReason.UNKNOWN,
        )
        for ((failure, reason) in cases) {
            val gateway = RejectedAuthTaskGateway(failure)
            val provider = FirebaseAuthSessionProvider(gateway)
            assertEquals(AuthSignInResult.Failure(reason), provider.signUp("fixture@example.test", "fixture"))
            assertEquals(1, gateway.signUpCalls)
            assertEquals(0, gateway.signInCalls)
            assertEquals(0, gateway.signOutCalls)
        }
    }
}

private class RejectedAuthTaskGateway(private val failure: Exception) : FirebaseAuthGateway {
    var signInCalls = 0
        private set
    var signUpCalls = 0
        private set
    var signOutCalls = 0
        private set

    override suspend fun signIn(email: String, password: String): FirebaseAuthUserSnapshot? {
        signInCalls++
        return awaitFailure()
    }

    override suspend fun signUp(email: String, password: String): FirebaseAuthUserSnapshot? {
        signUpCalls++
        return awaitFailure()
    }

    override suspend fun sendCurrentUserVerificationEmail(): Nothing = throw AssertionError("Unexpected verification")
    override suspend fun sendPasswordReset(email: String): Nothing = error("Unexpected password reset")
    override fun currentUserSnapshot(): Nothing = error("Unexpected session read")
    override suspend fun reloadCurrentUser(): Nothing = error("Unexpected reload")
    override suspend fun refreshCurrentUserToken(forceRefresh: Boolean): Nothing = error("Unexpected refresh")

    override fun signOut() {
        signOutCalls++
    }

    private fun awaitFailure(): FirebaseAuthUserSnapshot? =
        Tasks.await(Tasks.forException<FirebaseAuthUserSnapshot?>(failure))
}
