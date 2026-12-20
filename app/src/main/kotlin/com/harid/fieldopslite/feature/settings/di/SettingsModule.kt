package com.harid.fieldopslite.feature.settings.di

import com.harid.fieldopslite.feature.settings.data.PackageManagerAppInfoRepository
import com.harid.fieldopslite.feature.settings.domain.repository.AppInfoRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt bindings for the Settings feature. */
@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {
    @Binds
    @Singleton
    abstract fun bindAppInfoRepository(impl: PackageManagerAppInfoRepository): AppInfoRepository
}
