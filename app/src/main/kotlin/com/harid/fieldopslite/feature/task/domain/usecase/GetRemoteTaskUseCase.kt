package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import javax.inject.Inject

/** Fetches a single remote task record (active or tombstone) for the given owner. */
class GetRemoteTaskUseCase
@Inject
constructor(
    private val repository: TaskRemoteRepository,
) {
    suspend operator fun invoke(
        ownerId: String,
        taskId: String,
    ): AppOutcome<RemoteTaskRecord?, RemoteTaskError> = repository.getTask(ownerId, taskId)
}
