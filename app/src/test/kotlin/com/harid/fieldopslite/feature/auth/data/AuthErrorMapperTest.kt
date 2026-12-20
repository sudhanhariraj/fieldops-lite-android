package com.harid.fieldopslite.feature.auth.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.harid.fieldopslite.feature.auth.data.mapper.AuthErrorMapper
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AuthErrorMapperTest {
    private val mapper = AuthErrorMapper()

    @Test
    fun `FR-009 SC-001 SC-004 maps FirebaseAuthException error codes safely without leaking raw exceptions`() {
        val invalidCreds = mockk<FirebaseAuthInvalidCredentialsException> {
            every { errorCode } returns "ERROR_INVALID_CREDENTIAL"
        }
        val wrongPassword = mockk<FirebaseAuthInvalidCredentialsException> {
            every { errorCode } returns "ERROR_WRONG_PASSWORD"
        }
        val invalidEmail = mockk<FirebaseAuthInvalidCredentialsException> {
            every { errorCode } returns "ERROR_INVALID_EMAIL"
        }
        val userNotFound = mockk<FirebaseAuthInvalidUserException> {
            every { errorCode } returns "ERROR_USER_NOT_FOUND"
        }
        val userDisabled = mockk<FirebaseAuthInvalidUserException> {
            every { errorCode } returns "ERROR_USER_DISABLED"
        }
        val tokenExpired = mockk<FirebaseAuthInvalidUserException> {
            every { errorCode } returns "ERROR_USER_TOKEN_EXPIRED"
        }
        val collision = mockk<FirebaseAuthUserCollisionException> {
            every { errorCode } returns "ERROR_EMAIL_ALREADY_IN_USE"
        }
        val weakPassword = mockk<FirebaseAuthWeakPasswordException> {
            every { errorCode } returns "ERROR_WEAK_PASSWORD"
        }
        val tooManyRequests = mockk<FirebaseAuthException> {
            every { errorCode } returns "ERROR_TOO_MANY_REQUESTS"
        }
        val recentLogin = mockk<FirebaseAuthException> {
            every { errorCode } returns "ERROR_REQUIRES_RECENT_LOGIN"
        }

        assertEquals(AuthError.InvalidCredentials, mapper.map(invalidCreds))
        assertEquals(AuthError.InvalidCredentials, mapper.map(wrongPassword))
        assertEquals(AuthError.InvalidEmail, mapper.map(invalidEmail))
        assertEquals(AuthError.AccountNotFound, mapper.map(userNotFound))
        assertEquals(AuthError.UserDisabled, mapper.map(userDisabled))
        assertEquals(AuthError.RequiresRecentLogin, mapper.map(tokenExpired))
        assertEquals(AuthError.EmailAlreadyInUse, mapper.map(collision))
        assertEquals(AuthError.WeakPassword(6), mapper.map(weakPassword))
        assertEquals(AuthError.TooManyRequests, mapper.map(tooManyRequests))
        assertEquals(AuthError.RequiresRecentLogin, mapper.map(recentLogin))
    }

    @Test
    fun `FR-009 FR-011 SC-004 maps network, rate-limit, and unknown errors safely`() {
        val network = mockk<FirebaseNetworkException>()
        val tooMany = mockk<FirebaseTooManyRequestsException>()
        val unexpected = IllegalStateException("internal stack secret")

        assertEquals(AuthError.NetworkUnavailable, mapper.map(network))
        assertEquals(AuthError.TooManyRequests, mapper.map(tooMany))
        assertEquals(AuthError.Unknown, mapper.map(unexpected))
    }
}
