package com.harid.fieldopslite.feature.task.data.datasource

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** Feature 003 scope provider defaulting all local operations to [OwnerScope.DeviceLocal]. */
class DeviceLocalOwnerScopeProvider
@Inject
constructor() : OwnerScopeProvider {
    override fun observeActiveOwnerScope(): Flow<OwnerScope> = flowOf(OwnerScope.DeviceLocal)

    override fun currentOwnerScope(): OwnerScope = OwnerScope.DeviceLocal
}
