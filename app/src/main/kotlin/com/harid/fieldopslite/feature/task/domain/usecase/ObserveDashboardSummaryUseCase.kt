package com.harid.fieldopslite.feature.task.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.task.domain.model.DashboardSummary
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.SortDirection
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskSortOption
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.model.UpcomingTaskItem
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import javax.inject.Inject

/**
 * Computes reactive Dashboard workload totals and upcoming due-dated tasks strictly from
 * Feature 002's [ObserveTasksUseCase] and [TaskQueryEvaluator] (`US1`, `FR-001`, `FR-010`).
 */
class ObserveDashboardSummaryUseCase
@Inject
constructor(
    private val observeTasksUseCase: ObserveTasksUseCase,
    private val taskQueryEvaluator: TaskQueryEvaluator,
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(
        ownerScope: OwnerScope,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<AppOutcome<DashboardSummary, TaskError>> = observeTasksUseCase(ownerScope, TaskQuery()).map { outcome ->
        when (outcome) {
            is AppOutcome.Failure -> outcome
            is AppOutcome.Success -> {
                val allTasks = outcome.value
                val today = timeProvider.now().atZone(zoneId).toLocalDate()
                val upcoming = taskQueryEvaluator
                    .evaluate(allTasks, ownerScope, UPCOMING_QUERY)
                    .asSequence()
                    .filter { it.dueDate != null }
                    .take(MAX_UPCOMING_TASKS)
                    .map { task ->
                        UpcomingTaskItem(
                            task = task,
                            isOverdue = task.dueDate?.isBefore(today) == true,
                        )
                    }.toList()

                val overdueTotal = allTasks.count { task ->
                    task.status != TaskStatus.COMPLETED && task.dueDate?.isBefore(today) == true
                }

                AppOutcome.Success(
                    DashboardSummary(
                        totalCount = allTasks.size,
                        todoCount = allTasks.count { it.status == TaskStatus.TODO },
                        inProgressCount = allTasks.count { it.status == TaskStatus.IN_PROGRESS },
                        completedCount = allTasks.count { it.status == TaskStatus.COMPLETED },
                        upcomingTasks = upcoming,
                        overdueCount = overdueTotal,
                    ),
                )
            }
        }
    }

    companion object {
        const val MAX_UPCOMING_TASKS = 5

        private val UPCOMING_QUERY = TaskQuery(
            statuses = setOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS),
            sortBy = TaskSortOption.DUE_DATE,
            sortDirection = SortDirection.ASCENDING,
        )
    }
}
