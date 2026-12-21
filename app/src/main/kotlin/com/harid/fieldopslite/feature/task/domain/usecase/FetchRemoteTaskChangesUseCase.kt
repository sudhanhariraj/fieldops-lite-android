package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteChangePage
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.repository.TaskRemoteRepository
import javax.inject.Inject

/** Retrieves a deterministic paginated batch of remote task changes (including tombstones). */
class FetchRemoteTaskChangesUseCase
@Inject
constructor(
    private val repository: TaskRemoteRepository,
) {
    suspend operator fun invoke(
        ownerId: String,
        cursor: RemoteTaskCursor?,
        pageSize: Int = TaskRemoteRepository.DEFAULT_PAGE_SIZE,
        retentionHorizonDays: Int? = null,
    ): AppOutcome<RemoteChangePage, RemoteTaskError> = repository.fetchChanges(
        ownerId = ownerId,
        cursor = cursor,
        pageSize = pageSize,
        retentionHorizonDays = retentionHorizonDays,
    )
}
