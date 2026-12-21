package com.harid.fieldopslite.feature.sync.domain.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.flow.Flow

/** Pure-Kotlin contract for inspecting and atomically resolving task conflicts (`FR-001`–`FR-008`). */
interface ConflictResolutionRepository {
    fun observeConflict(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<ConflictSnapshot?, ConflictResolutionError>>

    suspend fun resolveConflict(
        ownerScope: OwnerScope,
        taskId: String,
        choice: ConflictResolutionChoice,
    ): AppOutcome<ConflictResolutionResult, ConflictResolutionError>
}
