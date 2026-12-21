package com.harid.fieldopslite.feature.sync.domain

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionResult
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import com.harid.fieldopslite.feature.sync.domain.repository.ConflictResolutionRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeConflictResolutionRepository : ConflictResolutionRepository {
    val conflictsFlow = MutableStateFlow<Map<Pair<OwnerScope, String>, ConflictSnapshot>>(emptyMap())
    var forcedObserveError: ConflictResolutionError? = null
    var forcedResolveError: ConflictResolutionError? = null
    var nextResolveResult: ConflictResolutionResult? = null
    val recordedResolutions = mutableListOf<Triple<OwnerScope, String, ConflictResolutionChoice>>()

    fun putConflict(snapshot: ConflictSnapshot) {
        conflictsFlow.value = conflictsFlow.value + ((snapshot.ownerScope to snapshot.taskId) to snapshot)
    }

    override fun observeConflict(
        ownerScope: OwnerScope,
        taskId: String,
    ): Flow<AppOutcome<ConflictSnapshot?, ConflictResolutionError>> = conflictsFlow.map { map ->
        forcedObserveError?.let { return@map AppOutcome.Failure(it) }
        AppOutcome.Success(map[ownerScope to taskId])
    }

    override suspend fun resolveConflict(
        ownerScope: OwnerScope,
        taskId: String,
        choice: ConflictResolutionChoice,
    ): AppOutcome<ConflictResolutionResult, ConflictResolutionError> {
        recordedResolutions += Triple(ownerScope, taskId, choice)
        forcedResolveError?.let { return AppOutcome.Failure(it) }
        val existing = conflictsFlow.value[ownerScope to taskId]
            ?: return AppOutcome.Failure(ConflictResolutionError.ConflictNotFound)
        conflictsFlow.value = conflictsFlow.value - (ownerScope to taskId)
        val defaultResult = ConflictResolutionResult(
            resolvedTaskId = existing.taskId,
            createdNewTaskId = if (choice is ConflictResolutionChoice.SaveAsNewTask) "new-${existing.taskId}" else null,
            queuedForSync = choice !is ConflictResolutionChoice.AcceptRemote &&
                choice !is ConflictResolutionChoice.AcceptDeletion,
        )
        return AppOutcome.Success(nextResolveResult ?: defaultResult)
    }
}
