package com.harid.fieldopslite.feature.sync.presentation.mapper

import androidx.annotation.StringRes
import com.harid.fieldopslite.R
import com.harid.fieldopslite.feature.sync.domain.model.SyncError

/** Maps pure-Kotlin [SyncError] values to Android string resources (`AGENTS.md` §5). */
@StringRes
fun SyncError.toMessageResId(): Int = when (this) {
    SyncError.FirebaseNotConfigured -> R.string.sync_error_not_configured
    SyncError.Unauthenticated -> R.string.sync_error_unauthenticated
    SyncError.SessionExpired -> R.string.sync_error_session_expired
    SyncError.NetworkUnavailable -> R.string.sync_error_network_unavailable
    SyncError.ServiceUnavailable -> R.string.sync_error_service_unavailable
    SyncError.RateLimited -> R.string.sync_error_rate_limited
    SyncError.PermissionDenied -> R.string.sync_error_permission_denied
    SyncError.InvalidRemoteData -> R.string.sync_error_invalid_remote_data
    SyncError.StorageFailure -> R.string.sync_error_storage_failure
    SyncError.Unknown -> R.string.sync_error_unknown
}
