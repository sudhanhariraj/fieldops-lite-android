package com.harid.fieldopslite.feature.task.domain.repository

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.flow.Flow

/** Provides the active task partition scope (`DeviceLocal` pre-sign-in or authenticated `Account`). */
interface OwnerScopeProvider {
    fun observeActiveOwnerScope(): Flow<OwnerScope>

    fun currentOwnerScope(): OwnerScope
}
