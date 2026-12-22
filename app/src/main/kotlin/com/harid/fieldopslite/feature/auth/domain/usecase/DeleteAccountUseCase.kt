package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.repository.SyncRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import javax.inject.Inject

/**
 * Orchestrates upfront re-authentication, sync cancellation, remote Firestore erasure,
 * Firebase Auth account deletion, and isolated local partition cleanup (`FR-001`–`FR-006`).
 */
class DeleteAccountUseCase
@Inject
constructor(
    private val authRepository: AuthRepository,
    private val taskRemoteRepository: TaskRemoteRepository,
    private val syncRepository: SyncRepository,
    private val validator: AuthValidator,
) {
    suspend operator fun invoke(password: String): AppOutcome<Unit, AuthError> {
        validator.validatePassword(password)?.let { return AppOutcome.Failure(it) }
        if (!authRepository.isFirebaseConfigured) {
            return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
        }
        val account = (authRepository.currentSession() as? AuthSession.Authenticated)?.account
            ?: return AppOutcome.Failure(AuthError.AccountNotFound)
        val ownerScope = OwnerScope.Account(account.userId)

        when (val reauth = authRepository.reauthenticateWithPassword(password)) {
            is AppOutcome.Failure -> return reauth
            is AppOutcome.Success -> Unit
        }

        syncRepository.cancelAccountSync(ownerScope)

        when (val remote = taskRemoteRepository.deleteAllUserData(account.userId)) {
            is AppOutcome.Failure -> return AppOutcome.Failure(mapRemoteError(remote.error))
            is AppOutcome.Success -> Unit
        }

        when (val deleteAuth = authRepository.deleteCurrentUser()) {
            is AppOutcome.Failure -> return deleteAuth
            is AppOutcome.Success -> Unit
        }

        return when (val cleanup = syncRepository.clearAccountPartition(ownerScope)) {
            is AppOutcome.Failure -> AppOutcome.Failure(mapSyncError(cleanup.error))
            is AppOutcome.Success -> AppOutcome.Success(Unit)
        }
    }

    private fun mapRemoteError(error: RemoteTaskError): AuthError = when (error) {
        RemoteTaskError.FirebaseNotConfigured -> AuthError.FirebaseNotConfigured
        RemoteTaskError.NetworkUnavailable -> AuthError.NetworkUnavailable
        RemoteTaskError.Unauthenticated,
        RemoteTaskError.PermissionDenied,
        -> AuthError.RequiresRecentLogin
        RemoteTaskError.RateLimited -> AuthError.TooManyRequests
        else -> AuthError.Unknown
    }

    private fun mapSyncError(error: SyncError): AuthError = when (error) {
        SyncError.FirebaseNotConfigured -> AuthError.FirebaseNotConfigured
        SyncError.NetworkUnavailable -> AuthError.NetworkUnavailable
        SyncError.Unauthenticated,
        SyncError.SessionExpired,
        SyncError.PermissionDenied,
        -> AuthError.RequiresRecentLogin
        SyncError.RateLimited -> AuthError.TooManyRequests
        else -> AuthError.Unknown
    }
}
