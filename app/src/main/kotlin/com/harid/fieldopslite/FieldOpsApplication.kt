package com.harid.fieldopslite

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.harid.fieldopslite.core.firebase.FirebaseAppCheckCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** Application entry point configuring Hilt DI, WorkManager, and safe Firebase App Check initialization. */
@HiltAndroidApp
class FieldOpsApplication :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var appCheckCoordinator: FirebaseAppCheckCoordinator

    override fun onCreate() {
        super.onCreate()
        appCheckCoordinator.initializeIfConfigured()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
