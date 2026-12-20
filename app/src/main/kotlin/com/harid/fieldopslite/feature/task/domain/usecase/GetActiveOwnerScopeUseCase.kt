package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Exposes the active [OwnerScope] without coupling callers to authentication state. */
class GetActiveOwnerScopeUseCase
@Inject
constructor(
    private val ownerScopeProvider: OwnerScopeProvider,
) {
    operator fun invoke(): Flow<OwnerScope> = ownerScopeProvider.observeActiveOwnerScope()

    fun current(): OwnerScope = ownerScopeProvider.currentOwnerScope()
}
