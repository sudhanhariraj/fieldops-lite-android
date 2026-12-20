package com.harid.fieldopslite.feature.task.domain.model

/** Pure-Kotlin task workload summary and top upcoming due-dated tasks for the Dashboard (`US1`, `FR-001`). */
data class DashboardSummary(
    val totalCount: Int,
    val todoCount: Int,
    val inProgressCount: Int,
    val completedCount: Int,
    val upcomingTasks: List<UpcomingTaskItem>,
    val overdueCount: Int = 0,
)

/** Incomplete task with a non-null calendar due date and overdue indicator. */
data class UpcomingTaskItem(
    val task: Task,
    val isOverdue: Boolean,
)
