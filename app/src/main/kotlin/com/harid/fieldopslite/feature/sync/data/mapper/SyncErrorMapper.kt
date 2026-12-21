package com.harid.fieldopslite.feature.sync.data.mapper

import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskError

/** Maps remote and local persistence errors into pure-Kotlin [SyncError] (`FR-009`). */
object SyncErrorMapper {
    fun fromRemote(error: RemoteTaskError): SyncError = when (error) {
        RemoteTaskError.FirebaseNotConfigured -> SyncError.FirebaseNotConfigured
        RemoteTaskError.Unauthenticated -> SyncError.Unauthenticated
        RemoteTaskError.PermissionDenied -> SyncError.PermissionDenied
        RemoteTaskError.NetworkUnavailable -> SyncError.NetworkUnavailable
        RemoteTaskError.Unavailable -> SyncError.ServiceUnavailable
        RemoteTaskError.RateLimited -> SyncError.RateLimited
        is RemoteTaskError.InvalidRemoteData -> SyncError.InvalidRemoteData
        is RemoteTaskError.NotFound,
        is RemoteTaskError.ValidationFailed,
        RemoteTaskError.InvalidCursor,
        RemoteTaskError.CursorStale,
        RemoteTaskError.Unknown,
        -> SyncError.Unknown
    }

    fun fromTask(error: TaskError): SyncError = when (error) {
        TaskError.StorageFailure -> SyncError.StorageFailure
        is TaskError.NotFound,
        is TaskError.Validation,
        -> SyncError.Unknown
    }

    fun toStorageCode(error: SyncError?): String? = when (error) {
        null -> null
        SyncError.FirebaseNotConfigured -> "FIREBASE_NOT_CONFIGURED"
        SyncError.Unauthenticated -> "UNAUTHENTICATED"
        SyncError.SessionExpired -> "SESSION_EXPIRED"
        SyncError.NetworkUnavailable -> "NETWORK_UNAVAILABLE"
        SyncError.ServiceUnavailable -> "SERVICE_UNAVAILABLE"
        SyncError.RateLimited -> "RATE_LIMITED"
        SyncError.PermissionDenied -> "PERMISSION_DENIED"
        SyncError.InvalidRemoteData -> "INVALID_REMOTE_DATA"
        SyncError.StorageFailure -> "STORAGE_FAILURE"
        SyncError.Unknown -> "UNKNOWN"
    }

    fun fromStorageCode(code: String?): SyncError? = when (code) {
        null -> null
        "FIREBASE_NOT_CONFIGURED" -> SyncError.FirebaseNotConfigured
        "UNAUTHENTICATED" -> SyncError.Unauthenticated
        "SESSION_EXPIRED" -> SyncError.SessionExpired
        "NETWORK_UNAVAILABLE" -> SyncError.NetworkUnavailable
        "SERVICE_UNAVAILABLE" -> SyncError.ServiceUnavailable
        "RATE_LIMITED" -> SyncError.RateLimited
        "PERMISSION_DENIED" -> SyncError.PermissionDenied
        "INVALID_REMOTE_DATA" -> SyncError.InvalidRemoteData
        "STORAGE_FAILURE" -> SyncError.StorageFailure
        else -> SyncError.Unknown
    }
}
