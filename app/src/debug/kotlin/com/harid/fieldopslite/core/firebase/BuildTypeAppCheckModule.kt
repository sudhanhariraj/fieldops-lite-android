package com.harid.fieldopslite.core.firebase

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Installs debug App Check attestation provider strictly for debug builds (`FR-001`). */
@Module
@InstallIn(SingletonComponent::class)
object BuildTypeAppCheckModule {
    @Provides
    @Singleton
    fun provideAppCheckProviderInstaller(): AppCheckProviderInstaller = AppCheckProviderInstaller {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance(),
        )
    }
}
