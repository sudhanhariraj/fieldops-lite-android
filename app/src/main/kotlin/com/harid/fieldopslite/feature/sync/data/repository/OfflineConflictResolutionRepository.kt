package com.harid.fieldopslite.feature.sync.data.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.IdGenerator
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.sync.data.local.SyncLocalStore
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.repository.ConflictResolutionRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room-backed [ConflictResolutionRepository] enforcing active account ownership (`FR-008`) and
 * atomic offline-first conflict resolution transactions (`FR-002`–`FR-005`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class OfflineConflictResolutionRepository
@Inject
constructor(
    private val authRepository: AuthRepository,
    private val localStore: SyncLocalStore,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
) : ConflictResolutionRepository {
    override fun observeConflict(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<ConflictSnapshot?, ConflictResolutionError>> {
        if (ownerScope !is OwnerScope.Account) {
            return flowOf(AppOutcome.Failure(ConflictResolutionError.OwnershipMismatch))
        }
        return authRepository.observeSession()
            .flatMapLatest { session ->
                when (session) {
                    is AuthSession.Authenticated -> {
                        if (session.account.userId != ownerScope.accountId) {
                            flowOf(AppOutcome.Failure(ConflictResolutionError.OwnershipMismatch))
                        } else {
                            localStore.observeConflict(ownerScope, taskId)
                                .map<ConflictSnapshot?, AppOutcome<ConflictSnapshot?, ConflictResolutionError>> { snapshot ->
                                    AppOutcome.Success(snapshot)
                                }
                        }
                    }

                    AuthSession.Loading,
                    AuthSession.Unauthenticated,
                    -> flowOf(AppOutcome.Failure(ConflictResolutionError.Unauthenticated))

                    is AuthSession.SessionExpired ->
                        flowOf(AppOutcome.Failure(ConflictResolutionError.SessionExpired))
                }
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(AppOutcome.Failure(ConflictResolutionError.StorageFailure))
            }
    }

    override suspend fun resolveConflict(
        ownerScope: OwnerScope,
        taskId: String,
        choice: ConflictResolutionChoice,
    ): AppOutcome<ConflictResolutionResult, ConflictResolutionError> {
        val guardError = verifyActiveOwner(ownerScope)
        if (guardError != null) {
            return AppOutcome.Failure(guardError)
        }
        val accountScope = ownerScope as OwnerScope.Account
        return try {
            localStore.resolveConflictAtomically(
                ownerScope = accountScope,
                taskId = taskId,
                choice = choice,
                newOperationId = idGenerator.newId(),
                newTaskId = idGenerator.newId(),
                now = timeProvider.now(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            AppOutcome.Failure(ConflictResolutionError.StorageFailure)
        }
    }

    private fun verifyActiveOwner(requestedScope: OwnerScope): ConflictResolutionError? {
        if (requestedScope !is OwnerScope.Account) {
            return ConflictResolutionError.OwnershipMismatch
        }
        return when (val session = authRepository.currentSession()) {
            is AuthSession.Authenticated -> {
                if (session.account.userId != requestedScope.accountId) {
                    ConflictResolutionError.OwnershipMismatch
                } else {
                    null
                }
            }

            AuthSession.Loading,
            AuthSession.Unauthenticated,
            -> ConflictResolutionError.Unauthenticated

            is AuthSession.SessionExpired -> ConflictResolutionError.SessionExpired
        }
    }
}
