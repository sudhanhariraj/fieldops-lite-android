package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import javax.inject.Inject

/** Creates a task remotely at revision 1 under the owner's remote task collection. */
class CreateRemoteTaskUseCase
@Inject
constructor(
    private val repository: TaskRemoteRepository,
) {
    suspend operator fun invoke(
        request: RemoteCreateTaskRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> = repository.createTask(request)
}
