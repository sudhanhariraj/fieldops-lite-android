package com.harid.fieldopslite.feature.task.presentation.detail

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.formatCalendarDate
import com.harid.fieldopslite.feature.task.presentation.mapper.formatTimestamp

@Immutable
data class TaskDetailUiModel(
    val id: String,
    val title: String,
    val description: String,
    val status: TaskStatus,
    val priority: TaskPriority,
    val dueDateText: String?,
    val createdAtText: String,
    val updatedAtText: String,
    val isOverdue: Boolean = false,
)

fun Task.toDetailUiModel(isOverdue: Boolean = false): TaskDetailUiModel = TaskDetailUiModel(
    id = id,
    title = title,
    description = description,
    status = status,
    priority = priority,
    dueDateText = dueDate?.let(::formatCalendarDate),
    createdAtText = formatTimestamp(createdAt),
    updatedAtText = formatTimestamp(updatedAt),
    isOverdue = isOverdue,
)

sealed interface TaskDetailUiState {
    data object Loading : TaskDetailUiState

    data class Content(
        val task: TaskDetailUiModel,
        val isConflicted: Boolean = false,
        val isUpdatingStatus: Boolean = false,
        val isDeleting: Boolean = false,
        val showDeleteConfirmation: Boolean = false,
        @param:StringRes val actionErrorResId: Int? = null,
    ) : TaskDetailUiState

    data class NotFound(@param:StringRes val messageResId: Int) : TaskDetailUiState

    data class Error(@param:StringRes val messageResId: Int) : TaskDetailUiState
}

sealed interface TaskDetailUiEvent {
    data object Retry : TaskDetailUiEvent

    data object NavigateBackClicked : TaskDetailUiEvent

    data object EditClicked : TaskDetailUiEvent

    data class ChangeStatus(val newStatus: TaskStatus) : TaskDetailUiEvent

    data object RequestDelete : TaskDetailUiEvent

    data object DismissDeleteConfirmation : TaskDetailUiEvent

    data object ConfirmDelete : TaskDetailUiEvent

    data object DismissActionError : TaskDetailUiEvent

    data object ResolveConflictClicked : TaskDetailUiEvent
}

sealed interface TaskDetailEffect {
    data object NavigateBack : TaskDetailEffect

    data class NavigateToEdit(val taskId: String) : TaskDetailEffect

    data object DeletedAndNavigateBack : TaskDetailEffect

    data class NavigateToConflict(val taskId: String) : TaskDetailEffect
}
