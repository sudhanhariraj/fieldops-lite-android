package com.harid.fieldopslite.feature.auth.domain.usecase

import com.harid.fieldopslite.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

/** Reports whether Firebase Authentication configuration (`google-services.json`) is active (`FR-011`). */
class GetAuthConfigurationStatusUseCase
@Inject
constructor(
    private val repository: AuthRepository,
) {
    operator fun invoke(): Boolean = repository.isFirebaseConfigured
}
