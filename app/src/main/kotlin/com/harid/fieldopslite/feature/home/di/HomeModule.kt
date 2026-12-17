package com.harid.fieldopslite.feature.home.di

import com.harid.fieldopslite.feature.home.data.DefaultDestinationRepository
import com.harid.fieldopslite.feature.home.domain.DestinationRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt module wiring foundation home data sources and repositories. */
@Module
@InstallIn(SingletonComponent::class)
abstract class HomeModule {
    @Binds
    @Singleton
    abstract fun bindDestinationRepository(
        impl: DefaultDestinationRepository,
    ): DestinationRepository
}
