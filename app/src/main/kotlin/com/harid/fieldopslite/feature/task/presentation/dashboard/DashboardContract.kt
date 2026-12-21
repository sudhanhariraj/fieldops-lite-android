package com.harid.fieldopslite.feature.task.presentation.dashboard

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.harid.fieldopslite.feature.task.domain.model.DashboardSummary
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel
import com.harid.fieldopslite.feature.task.presentation.mapper.toListItemUiModel

@Immutable
data class DashboardSummaryUiModel(
    val totalCount: Int,
    val todoCount: Int,
    val inProgressCount: Int,
    val completedCount: Int,
    val upcomingTasks: List<TaskListItemUiModel>,
    val overdueCount: Int = 0,
)

fun DashboardSummary.toUiModel(): DashboardSummaryUiModel = DashboardSummaryUiModel(
    totalCount = totalCount,
    todoCount = todoCount,
    inProgressCount = inProgressCount,
    completedCount = completedCount,
    upcomingTasks = upcomingTasks.map { item -> item.task.toListItemUiModel(isOverdue = item.isOverdue) },
    overdueCount = overdueCount,
)

@Immutable
sealed interface DashboardSyncBadgeUi {
    data object OfflineReady : DashboardSyncBadgeUi

    data object Synced : DashboardSyncBadgeUi

    data class Pending(val count: Int) : DashboardSyncBadgeUi

    data object Syncing : DashboardSyncBadgeUi

    data object Failed : DashboardSyncBadgeUi

    data class Conflicted(val count: Int) : DashboardSyncBadgeUi
}

sealed interface DashboardUiState {
    data object Loading : DashboardUiState

    data object Empty : DashboardUiState

    data class Content(val summary: DashboardSummaryUiModel) : DashboardUiState

    data class Error(@param:StringRes val messageResId: Int) : DashboardUiState
}

sealed interface DashboardUiEvent {
    data object Retry : DashboardUiEvent

    data object CreateTaskClicked : DashboardUiEvent

    data object ViewAllTasksClicked : DashboardUiEvent

    data class OpenTaskClicked(val taskId: String) : DashboardUiEvent

    data class ChangeTaskStatus(val taskId: String, val newStatus: TaskStatus) : DashboardUiEvent
}

sealed interface DashboardEffect {
    data object NavigateToCreateTask : DashboardEffect

    data object NavigateToTaskList : DashboardEffect

    data class NavigateToTaskDetail(val taskId: String) : DashboardEffect

    data class ShowMessage(@param:StringRes val messageResId: Int) : DashboardEffect
}
