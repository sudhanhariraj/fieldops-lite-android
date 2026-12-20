package com.harid.fieldopslite.feature.auth.di

import com.harid.fieldopslite.feature.auth.data.datasource.AuthRemoteDataSource
import com.harid.fieldopslite.feature.auth.data.datasource.FirebaseAuthRemoteDataSource
import com.harid.fieldopslite.feature.auth.data.repository.FirebaseAuthRepository
import com.harid.fieldopslite.feature.auth.data.scope.SessionOwnerScopeProvider
import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import com.harid.fieldopslite.feature.task.domain.repository.OwnerScopeProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt bindings for authentication data sources, repository, and session-scoped partition provider. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    @Singleton
    abstract fun bindAuthRemoteDataSource(impl: FirebaseAuthRemoteDataSource): AuthRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindOwnerScopeProvider(impl: SessionOwnerScopeProvider): OwnerScopeProvider
}
