package com.harid.fieldopslite.feature.task.domain.query

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.SortDirection
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskSortOption
import java.time.LocalDate
import javax.inject.Inject

/**
 * Pure Kotlin search, filter, and deterministic sort evaluator (`FR-006`, `FR-008`, `FR-018`).
 * Guarantees identical ordering across Room-backed and in-memory repositories.
 */
class TaskQueryEvaluator
@Inject
constructor() {
    fun evaluate(
        tasks: List<Task>,
        ownerScope: OwnerScope,
        query: TaskQuery,
    ): List<Task> {
        val normalizedSearch = query.searchQuery.trim()
        return tasks
            .asSequence()
            .filter { it.ownerScope == ownerScope && it.deletedAt == null }
            .filter { task ->
                normalizedSearch.isEmpty() ||
                    task.title.contains(normalizedSearch, ignoreCase = true) ||
                    task.description.contains(normalizedSearch, ignoreCase = true)
            }
            .filter { task ->
                query.statuses.isEmpty() || task.status in query.statuses
            }
            .filter { task ->
                query.priorities.isEmpty() || task.priority in query.priorities
            }
            .sortedWith(comparatorFor(query.sortBy, query.effectiveDirection))
            .toList()
    }

    private fun comparatorFor(
        sortBy: TaskSortOption,
        direction: SortDirection,
    ): Comparator<Task> = when (sortBy) {
        TaskSortOption.CREATED_AT -> Comparator { a, b ->
            val primary = compareByDirection(a.createdAt, b.createdAt, direction)
            if (primary != 0) return@Comparator primary
            val updated = compareByDirection(a.updatedAt, b.updatedAt, direction)
            if (updated != 0) return@Comparator updated
            a.id.compareTo(b.id)
        }

        TaskSortOption.DUE_DATE -> Comparator { a, b ->
            val due = compareDueDatesNullsLast(a.dueDate, b.dueDate, direction)
            if (due != 0) return@Comparator due
            val priority = b.priority.rank.compareTo(a.priority.rank)
            if (priority != 0) return@Comparator priority
            val created = b.createdAt.compareTo(a.createdAt)
            if (created != 0) return@Comparator created
            a.id.compareTo(b.id)
        }

        TaskSortOption.PRIORITY -> Comparator { a, b ->
            val priority = compareByDirection(a.priority.rank, b.priority.rank, direction)
            if (priority != 0) return@Comparator priority
            val due = compareDueDatesNullsLast(a.dueDate, b.dueDate, SortDirection.ASCENDING)
            if (due != 0) return@Comparator due
            val created = b.createdAt.compareTo(a.createdAt)
            if (created != 0) return@Comparator created
            a.id.compareTo(b.id)
        }
    }

    private fun <T : Comparable<T>> compareByDirection(
        a: T,
        b: T,
        direction: SortDirection,
    ): Int = when (direction) {
        SortDirection.ASCENDING -> a.compareTo(b)
        SortDirection.DESCENDING -> b.compareTo(a)
    }

    private fun compareDueDatesNullsLast(
        a: LocalDate?,
        b: LocalDate?,
        direction: SortDirection,
    ): Int = when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        else -> compareByDirection(a, b, direction)
    }
}
