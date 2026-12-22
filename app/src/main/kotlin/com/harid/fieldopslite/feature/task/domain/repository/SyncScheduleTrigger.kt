package com.harid.fieldopslite.feature.task.domain.repository

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope

/**
 * Pure-Kotlin boundary triggered after account task mutations so background synchronization
 * can be scheduled without coupling `feature/task` to WorkManager (`FR-002`).
 */
fun interface SyncScheduleTrigger {
    fun scheduleSyncForAccount(ownerScope: OwnerScope.Account)

    fun cancelSyncForAccount(ownerScope: OwnerScope.Account) {}
}
