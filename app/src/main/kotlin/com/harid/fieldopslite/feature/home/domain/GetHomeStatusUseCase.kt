package com.harid.fieldopslite.feature.home.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** Returns initial readiness state for the home screen before feature specs are added. */
class GetHomeStatusUseCase
@Inject
constructor() {
    operator fun invoke(): Flow<Boolean> = flowOf(true)
}
