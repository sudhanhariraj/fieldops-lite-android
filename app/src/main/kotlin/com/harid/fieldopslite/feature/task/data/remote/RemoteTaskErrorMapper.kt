package com.harid.fieldopslite.feature.task.data.remote

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import javax.inject.Inject

/** Maps Firebase/Firestore exceptions strictly to pure-Kotlin [RemoteTaskError] (`FR-009`). */
class RemoteTaskErrorMapper
@Inject
constructor() {
    fun map(throwable: Throwable): RemoteTaskError = when (throwable) {
        is FirebaseNetworkException -> RemoteTaskError.NetworkUnavailable
        is FirebaseTooManyRequestsException -> RemoteTaskError.RateLimited
        is FirebaseAuthException -> RemoteTaskError.Unauthenticated
        is FirebaseFirestoreException -> mapFirestoreCodeName(throwable.code.name)
        else -> RemoteTaskError.Unknown
    }

    internal fun mapFirestoreCodeName(codeName: String): RemoteTaskError = when (codeName) {
        "UNAUTHENTICATED" -> RemoteTaskError.Unauthenticated
        "PERMISSION_DENIED" -> RemoteTaskError.PermissionDenied
        "NOT_FOUND" -> RemoteTaskError.NotFound("")
        "INVALID_ARGUMENT",
        "FAILED_PRECONDITION",
        "OUT_OF_RANGE",
        -> RemoteTaskError.ValidationFailed("Remote validation rejected request")

        "RESOURCE_EXHAUSTED" -> RemoteTaskError.RateLimited
        "UNAVAILABLE",
        "DEADLINE_EXCEEDED",
        "ABORTED",
        -> RemoteTaskError.Unavailable

        "DATA_LOSS" -> RemoteTaskError.InvalidRemoteData(null)
        else -> RemoteTaskError.Unknown
    }
}
