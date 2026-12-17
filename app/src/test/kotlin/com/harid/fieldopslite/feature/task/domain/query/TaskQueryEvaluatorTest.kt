package com.harid.fieldopslite.feature.task.domain.query

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.SortDirection
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskSortOption
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class TaskQueryEvaluatorTest {
    private val evaluator = TaskQueryEvaluator()
    private val account = OwnerScope.Account("user-1")
    private val t1 = Instant.parse("2026-12-17T08:00:00Z")
    private val t2 = Instant.parse("2026-12-17T09:00:00Z")
    private val t3 = Instant.parse("2026-12-17T10:00:00Z")

    private fun task(
        id: String,
        title: String = "Task $id",
        description: String = "",
        priority: TaskPriority = TaskPriority.MEDIUM,
        status: TaskStatus = TaskStatus.TODO,
        dueDate: LocalDate? = null,
        createdAt: Instant = t1,
        updatedAt: Instant = createdAt,
        deletedAt: Instant? = null,
        ownerScope: OwnerScope = account,
    ) = Task(
        id = id,
        ownerScope = ownerScope,
        title = title,
        description = description,
        priority = priority,
        status = status,
        dueDate = dueDate,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        revision = 0L,
    )

    @Test
    fun `FR-006 FR-008 FR-012 US2 excludes tombstones and other owners and searches title and description case-insensitively`() {
        val tasks = listOf(
            task(id = "1", title = "Check 100% valve", description = "North"),
            task(id = "2", title = "Pump review", description = "Inspect VALVE_02"),
            task(id = "3", title = "Deleted valve", deletedAt = t2),
            task(id = "4", title = "Other owner valve", ownerScope = OwnerScope.DeviceLocal),
            task(id = "5", title = "Unrelated", description = "Pipe"),
        )

        val matched = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(searchQuery = "  valve "),
        )

        assertEquals(listOf("1", "2"), matched.map { it.id })

        val literalPercent = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(searchQuery = "100%"),
        )
        assertEquals(listOf("1"), literalPercent.map { it.id })
    }

    @Test
    fun `FR-006 US2 filters by status and priority sets`() {
        val tasks = listOf(
            task(id = "a", status = TaskStatus.TODO, priority = TaskPriority.HIGH),
            task(id = "b", status = TaskStatus.IN_PROGRESS, priority = TaskPriority.HIGH),
            task(id = "c", status = TaskStatus.IN_PROGRESS, priority = TaskPriority.LOW),
            task(id = "d", status = TaskStatus.COMPLETED, priority = TaskPriority.MEDIUM),
        )

        val result = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(
                statuses = setOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS),
                priorities = setOf(TaskPriority.HIGH),
            ),
        )

        assertEquals(listOf("a", "b"), result.map { it.id })
    }

    @Test
    fun `FR-006 FR-018 US2 SC-005 sorts by DUE_DATE placing missing due dates last and breaking ties deterministically`() {
        val tasks = listOf(
            task(id = "no-due-low", priority = TaskPriority.LOW, dueDate = null, createdAt = t1),
            task(id = "no-due-high", priority = TaskPriority.HIGH, dueDate = null, createdAt = t2),
            task(
                id = "due-later",
                priority = TaskPriority.HIGH,
                dueDate = LocalDate.of(2026, 12, 25),
                createdAt = t1,
            ),
            task(
                id = "due-same-b",
                priority = TaskPriority.HIGH,
                dueDate = LocalDate.of(2026, 12, 20),
                createdAt = t1,
            ),
            task(
                id = "due-same-a",
                priority = TaskPriority.HIGH,
                dueDate = LocalDate.of(2026, 12, 20),
                createdAt = t1,
            ),
            task(
                id = "due-same-med",
                priority = TaskPriority.MEDIUM,
                dueDate = LocalDate.of(2026, 12, 20),
                createdAt = t3,
            ),
        )

        val asc = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(sortBy = TaskSortOption.DUE_DATE),
        )
        assertEquals(
            listOf("due-same-a", "due-same-b", "due-same-med", "due-later", "no-due-high", "no-due-low"),
            asc.map { it.id },
        )

        val desc = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(sortBy = TaskSortOption.DUE_DATE, sortDirection = SortDirection.DESCENDING),
        )
        assertEquals(
            listOf("due-later", "due-same-a", "due-same-b", "due-same-med", "no-due-high", "no-due-low"),
            desc.map { it.id },
        )
    }

    @Test
    fun `FR-006 US2 SC-005 sorts by CREATED_AT and PRIORITY in both directions with deterministic tie-breakers`() {
        val tasks = listOf(
            task(id = "t-b", priority = TaskPriority.HIGH, createdAt = t1, dueDate = LocalDate.of(2026, 12, 22)),
            task(id = "t-a", priority = TaskPriority.HIGH, createdAt = t1, dueDate = LocalDate.of(2026, 12, 22)),
            task(id = "t-c", priority = TaskPriority.MEDIUM, createdAt = t3, dueDate = null),
            task(id = "t-d", priority = TaskPriority.LOW, createdAt = t2, dueDate = LocalDate.of(2026, 12, 19)),
        )

        val createdDesc = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(sortBy = TaskSortOption.CREATED_AT),
        )
        assertEquals(listOf("t-c", "t-d", "t-a", "t-b"), createdDesc.map { it.id })

        val createdAsc = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(sortBy = TaskSortOption.CREATED_AT, sortDirection = SortDirection.ASCENDING),
        )
        assertEquals(listOf("t-a", "t-b", "t-d", "t-c"), createdAsc.map { it.id })

        val priorityDesc = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(sortBy = TaskSortOption.PRIORITY),
        )
        assertEquals(listOf("t-a", "t-b", "t-c", "t-d"), priorityDesc.map { it.id })

        val priorityAsc = evaluator.evaluate(
            tasks = tasks,
            ownerScope = account,
            query = TaskQuery(sortBy = TaskSortOption.PRIORITY, sortDirection = SortDirection.ASCENDING),
        )
        assertEquals(listOf("t-d", "t-c", "t-a", "t-b"), priorityAsc.map { it.id })
    }
}
