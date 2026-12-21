package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import javax.inject.Inject

/** Applies a revision-checked remote task update, reporting conflicts without silent overwrites. */
class UpdateRemoteTaskUseCase
@Inject
constructor(
    private val repository: TaskRemoteRepository,
) {
    suspend operator fun invoke(
        request: RemoteUpdateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> = repository.updateTask(request)
}
