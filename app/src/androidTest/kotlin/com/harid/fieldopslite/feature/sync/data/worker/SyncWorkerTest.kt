package com.harid.fieldopslite.feature.sync.data.worker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.data.engine.SyncRunner
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies [SyncWorker] retry vs. terminal result mapping (`FR-002`, `FR-009`, `SC-002`, `SC-006`). */
@RunWith(AndroidJUnit4::class)
class SyncWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun buildWorker(
        outcome: AppOutcome<SyncRunOutcome, SyncError>,
    ): SyncWorker = TestListenableWorkerBuilder<SyncWorker>(context)
        .setWorkerFactory(
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker = SyncWorker(
                    appContext = appContext,
                    workerParams = workerParameters,
                    syncRunner = SyncRunner { outcome },
                )
            },
        )
        .build()

    @Test
    fun syncWorker_FR002_FR009_mapsSucceededTransientAndAuthOutcomes() = runBlocking {
        assertEquals(
            ListenableWorker.Result.success(),
            buildWorker(AppOutcome.Success(SyncRunOutcome.Succeeded(1, 0, 0))).doWork(),
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            buildWorker(
                AppOutcome.Success(
                    SyncRunOutcome.PartialFailure(1, 0, 0, SyncError.NetworkUnavailable),
                ),
            ).doWork(),
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            buildWorker(AppOutcome.Failure(SyncError.ServiceUnavailable)).doWork(),
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            buildWorker(AppOutcome.Failure(SyncError.RateLimited)).doWork(),
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            buildWorker(AppOutcome.Failure(SyncError.PermissionDenied)).doWork(),
        )
        // Unauthenticated / FirebaseNotConfigured stops cleanly without spinning retries
        assertEquals(
            ListenableWorker.Result.success(),
            buildWorker(AppOutcome.Failure(SyncError.Unauthenticated)).doWork(),
        )
    }
}
