package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteSnapshotPage
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import javax.inject.Inject

/** Retrieves a paginated full remote snapshot for deletion-recovery reconciliation. */
class FetchAllRemoteTasksUseCase
@Inject
constructor(
    private val repository: TaskRemoteRepository,
) {
    suspend operator fun invoke(
        ownerId: String,
        pageToken: String? = null,
        pageSize: Int = TaskRemoteRepository.DEFAULT_PAGE_SIZE,
    ): AppOutcome<RemoteSnapshotPage, RemoteTaskError> = repository.fetchAllTasks(
        ownerId = ownerId,
        pageToken = pageToken,
        pageSize = pageSize,
    )
}
