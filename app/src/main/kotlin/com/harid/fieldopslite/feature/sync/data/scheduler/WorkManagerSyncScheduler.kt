package com.harid.fieldopslite.feature.sync.data.scheduler

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.harid.fieldopslite.feature.sync.data.worker.SyncWorker
import com.harid.fieldopslite.feature.task.data.mapper.OwnerScopeMapper
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.repository.SyncScheduleTrigger
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Schedules unique WorkManager background sync jobs per [OwnerScope.Account] (`FR-002`, `FR-009`). */
@Singleton
class WorkManagerSyncScheduler
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
) : SyncScheduleTrigger {
    override fun scheduleSyncForAccount(ownerScope: OwnerScope.Account) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                INITIAL_BACKOFF_SECONDS,
                TimeUnit.SECONDS,
            )
            .addTag(SYNC_WORK_TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(ownerKey),
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    override fun cancelSyncForAccount(ownerScope: OwnerScope.Account) {
        val ownerKey = OwnerScopeMapper.toStorageKey(ownerScope)
        WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(ownerKey))
    }

    companion object {
        private const val SYNC_WORK_TAG = "fieldops_sync"
        private const val INITIAL_BACKOFF_SECONDS = 30L

        fun uniqueWorkName(ownerKey: String): String = "fieldops_sync_$ownerKey"
    }
}
