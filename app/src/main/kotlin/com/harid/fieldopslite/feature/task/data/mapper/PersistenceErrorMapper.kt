package com.harid.fieldopslite.feature.task.data.mapper

import com.harid.fieldopslite.feature.task.domain.model.TaskError
import kotlinx.coroutines.CancellationException

/** Maps storage and database failures into domain-safe [TaskError.StorageFailure] values (`FR-011`). */
object PersistenceErrorMapper {
    fun map(throwable: Throwable): TaskError {
        if (throwable is CancellationException) {
            throw throwable
        }
        return TaskError.StorageFailure
    }
}
