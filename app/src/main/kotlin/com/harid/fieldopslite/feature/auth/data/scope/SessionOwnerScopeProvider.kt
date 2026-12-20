package com.harid.fieldopslite.feature.auth.data.scope

import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dynamically maps the active [AuthSession] to an isolated [OwnerScope] partition (`FR-006`, `FR-008`),
 * keeping pre-sign-in and signed-out state scoped to [OwnerScope.DeviceLocal] without touching local account records.
 */
@Singleton
class SessionOwnerScopeProvider
@Inject
constructor(
    private val authRepository: AuthRepository,
) : OwnerScopeProvider {
    override fun observeActiveOwnerScope(): Flow<OwnerScope> = authRepository
        .observeSession()
        .map { session -> session.toOwnerScope() }
        .distinctUntilChanged()

    override fun currentOwnerScope(): OwnerScope = authRepository.currentSession().toOwnerScope()

    private fun AuthSession.toOwnerScope(): OwnerScope = when (this) {
        is AuthSession.Authenticated -> OwnerScope.Account(account.userId)
        AuthSession.Loading,
        AuthSession.Unauthenticated,
        is AuthSession.SessionExpired,
        -> OwnerScope.DeviceLocal
    }
}
