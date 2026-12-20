package com.harid.fieldopslite.feature.task.presentation.list

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.harid.fieldopslite.feature.task.domain.model.SortDirection
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskSortOption
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel

@Immutable
data class TaskListUiState(
    val criteria: TaskQuery = TaskQuery(),
    val isLoading: Boolean = true,
    val tasks: List<TaskListItemUiModel> = emptyList(),
    @param:StringRes val errorMessageResId: Int? = null,
) {
    val hasAnyFilterOrSearch: Boolean
        get() = criteria.searchQuery.isNotBlank() ||
            criteria.statuses.isNotEmpty() ||
            criteria.priorities.isNotEmpty()
}

sealed interface TaskListUiEvent {
    data class SearchQueryChanged(val query: String) : TaskListUiEvent

    data class ToggleStatusFilter(val status: TaskStatus) : TaskListUiEvent

    data class TogglePriorityFilter(val priority: TaskPriority) : TaskListUiEvent

    data class SelectSort(
        val sortBy: TaskSortOption,
        val sortDirection: SortDirection? = null,
    ) : TaskListUiEvent

    data object ClearCriteria : TaskListUiEvent

    data object Retry : TaskListUiEvent

    data class OpenTaskClicked(val taskId: String) : TaskListUiEvent

    data object CreateTaskClicked : TaskListUiEvent

    data class ChangeTaskStatus(val taskId: String, val newStatus: TaskStatus) : TaskListUiEvent
}

sealed interface TaskListEffect {
    data class NavigateToTaskDetail(val taskId: String) : TaskListEffect

    data object NavigateToCreateTask : TaskListEffect

    data class ShowMessage(@param:StringRes val messageResId: Int) : TaskListEffect
}
