package com.harid.fieldopslite.core.firebase

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Installs Play Integrity App Check attestation provider in release builds (`FR-001`). */
@Module
@InstallIn(SingletonComponent::class)
object BuildTypeAppCheckModule {
    @Provides
    @Singleton
    fun provideAppCheckProviderInstaller(): AppCheckProviderInstaller = AppCheckProviderInstaller {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance(),
        )
    }
}
