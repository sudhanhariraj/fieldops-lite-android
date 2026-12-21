package com.harid.fieldopslite.feature.task.data.remote

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RemoteTaskErrorMapperTest {
    private val mapper = RemoteTaskErrorMapper()

    @Test
    fun `FR-009 SC-004 maps Firestore status codes safely without leaking backend types`() {
        assertEquals(RemoteTaskError.Unauthenticated, mapper.mapFirestoreCodeName("UNAUTHENTICATED"))
        assertEquals(RemoteTaskError.PermissionDenied, mapper.mapFirestoreCodeName("PERMISSION_DENIED"))
        assertEquals(RemoteTaskError.RateLimited, mapper.mapFirestoreCodeName("RESOURCE_EXHAUSTED"))
        assertEquals(RemoteTaskError.Unavailable, mapper.mapFirestoreCodeName("UNAVAILABLE"))
        assertEquals(RemoteTaskError.Unavailable, mapper.mapFirestoreCodeName("DEADLINE_EXCEEDED"))
        assertEquals(RemoteTaskError.Unavailable, mapper.mapFirestoreCodeName("ABORTED"))
        assertTrue(mapper.mapFirestoreCodeName("INVALID_ARGUMENT") is RemoteTaskError.ValidationFailed)
        assertTrue(mapper.mapFirestoreCodeName("FAILED_PRECONDITION") is RemoteTaskError.ValidationFailed)
        assertEquals(
            RemoteTaskError.InvalidRemoteData(null),
            mapper.mapFirestoreCodeName("DATA_LOSS"),
        )
        assertEquals(RemoteTaskError.Unknown, mapper.mapFirestoreCodeName("INTERNAL"))
    }

    @Test
    fun `FR-009 FR-011 SC-004 maps network, rate-limit, auth, and unexpected exceptions safely`() {
        assertEquals(RemoteTaskError.NetworkUnavailable, mapper.map(mockk<FirebaseNetworkException>()))
        assertEquals(RemoteTaskError.RateLimited, mapper.map(mockk<FirebaseTooManyRequestsException>()))
        assertEquals(
            RemoteTaskError.Unauthenticated,
            mapper.map(mockk<FirebaseAuthException> { every { errorCode } returns "ERROR_USER_TOKEN_EXPIRED" }),
        )
        assertEquals(RemoteTaskError.Unknown, mapper.map(IllegalStateException("internal stack detail")))
    }
}
