package com.harid.fieldopslite.feature.task.domain.model

/** Supported task sorting fields (`FR-006`). */
enum class TaskSortOption(val defaultDirection: SortDirection) {
    CREATED_AT(SortDirection.DESCENDING),
    DUE_DATE(SortDirection.ASCENDING),
    PRIORITY(SortDirection.DESCENDING),
}

/** Sort direction applied to [TaskSortOption]. */
enum class SortDirection {
    ASCENDING,
    DESCENDING,
}

/** Search, filter, and deterministic sort parameters for task queries. */
data class TaskQuery(
    val searchQuery: String = "",
    val statuses: Set<TaskStatus> = emptySet(),
    val priorities: Set<TaskPriority> = emptySet(),
    val sortBy: TaskSortOption = TaskSortOption.CREATED_AT,
    val sortDirection: SortDirection? = null,
) {
    /** Effective direction resolving `null` to [TaskSortOption.defaultDirection]. */
    val effectiveDirection: SortDirection
        get() = sortDirection ?: sortBy.defaultDirection
}
