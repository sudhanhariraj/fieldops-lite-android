package com.harid.fieldopslite.feature.task.presentation.mapper

import com.harid.fieldopslite.R
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class TaskUiMappersTest {
    @Test
    fun `FR-006 maps all TaskError variants to expected string resources and arguments`() {
        assertEquals(
            UiText.Resource(R.string.error_blank_title),
            TaskError.Validation.BlankTitle.toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_title_too_long, listOf(120, 125)),
            TaskError.Validation.TitleTooLong(120, 125).toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_description_too_long, listOf(2000, 2050)),
            TaskError.Validation.DescriptionTooLong(2000, 2050).toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_invalid_priority),
            TaskError.Validation.InvalidPriority("BAD").toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_invalid_status),
            TaskError.Validation.InvalidStatus("BAD").toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_invalid_due_date),
            TaskError.Validation.InvalidDueDate("2026-99-99").toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_invalid_owner_scope),
            TaskError.Validation.InvalidOwnerScope.toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_invalid_task_id),
            TaskError.Validation.InvalidTaskId.toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_invalid_revision),
            TaskError.Validation.InvalidRevision(-1L).toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_task_not_found),
            TaskError.NotFound("task-1").toUiText(),
        )
        assertEquals(
            UiText.Resource(R.string.error_storage_failure),
            TaskError.StorageFailure.toUiText(),
        )
    }

    @Test
    fun `FR-008 maps TaskStatus and TaskPriority to string resources`() {
        assertEquals(R.string.status_todo, TaskStatus.TODO.labelResId())
        assertEquals(R.string.status_in_progress, TaskStatus.IN_PROGRESS.labelResId())
        assertEquals(R.string.status_completed, TaskStatus.COMPLETED.labelResId())

        assertEquals(R.string.priority_low, TaskPriority.LOW.labelResId())
        assertEquals(R.string.priority_medium, TaskPriority.MEDIUM.labelResId())
        assertEquals(R.string.priority_high, TaskPriority.HIGH.labelResId())
    }

    @Test
    fun `FR-008 formats calendar dueDate without timezone shift and formats timestamps deterministically`() {
        val dueDate = LocalDate.of(2026, 12, 25)
        val instant = Instant.parse("2026-12-18T10:15:00Z")

        assertEquals("2026-12-25", formatCalendarDate(dueDate))
        val formattedInstant = formatTimestamp(instant, ZoneOffset.UTC)
        assertTrue(formattedInstant.contains("2026"))
        assertTrue(formattedInstant.contains("10:15"))
    }

    @Test
    fun `FR-001 FR-003 nextQuickStatus cycles TODO to IN_PROGRESS to COMPLETED to TODO`() {
        assertEquals(TaskStatus.IN_PROGRESS, TaskStatus.TODO.nextQuickStatus())
        assertEquals(TaskStatus.COMPLETED, TaskStatus.IN_PROGRESS.nextQuickStatus())
        assertEquals(TaskStatus.TODO, TaskStatus.COMPLETED.nextQuickStatus())
    }
}
