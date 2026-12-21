package com.harid.fieldopslite.feature.sync.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.data.engine.SyncRunner
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** WorkManager worker executing best-effort owner-scoped synchronization via shared [SyncRunner]. */
@HiltWorker
class SyncWorker
@AssistedInject
constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncRunner: SyncRunner,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result = when (val outcome = syncRunner.sync()) {
        is AppOutcome.Success -> when (val run = outcome.value) {
            is SyncRunOutcome.Succeeded,
            SyncRunOutcome.NothingToSync,
            SyncRunOutcome.StoppedByAccountChange,
            -> Result.success()

            is SyncRunOutcome.PartialFailure -> if (isRetryable(run.error)) {
                Result.retry()
            } else {
                Result.failure()
            }
        }

        is AppOutcome.Failure -> when (outcome.error) {
            SyncError.FirebaseNotConfigured,
            SyncError.Unauthenticated,
            SyncError.SessionExpired,
            -> Result.success()

            SyncError.NetworkUnavailable,
            SyncError.ServiceUnavailable,
            SyncError.RateLimited,
            -> Result.retry()

            SyncError.PermissionDenied,
            SyncError.InvalidRemoteData,
            SyncError.StorageFailure,
            SyncError.Unknown,
            -> Result.failure()
        }
    }

    private fun isRetryable(error: SyncError): Boolean = when (error) {
        SyncError.NetworkUnavailable,
        SyncError.ServiceUnavailable,
        SyncError.RateLimited,
        -> true

        SyncError.FirebaseNotConfigured,
        SyncError.Unauthenticated,
        SyncError.SessionExpired,
        SyncError.PermissionDenied,
        SyncError.InvalidRemoteData,
        SyncError.StorageFailure,
        SyncError.Unknown,
        -> false
    }
}
