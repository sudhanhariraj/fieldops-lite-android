package com.harid.fieldopslite.feature.task.domain.validation

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskRawInput
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class TaskValidatorTest {
    private val validator = TaskValidator()

    @Test
    fun `FR-005 US3 SC-004 rejects blank or whitespace-only title after trimming`() {
        val result = validator.validateDraft(TaskDraft(title = "   \t\n  "))

        assertEquals(AppOutcome.Failure(TaskError.Validation.BlankTitle), result)
    }

    @Test
    fun `FR-005 US3 trims title and description and accepts 120 and 2000 Unicode code points`() {
        val emoji = "\uD83D\uDE80" // 1 code point, 2 UTF-16 chars
        val maxTitle = emoji.repeat(120)
        val maxDescription = emoji.repeat(2_000)

        val result = validator.validateDraft(
            TaskDraft(
                title = "  $maxTitle  ",
                description = "  $maxDescription  ",
                priority = TaskPriority.HIGH,
                status = TaskStatus.IN_PROGRESS,
                dueDate = LocalDate.of(2026, 12, 24),
            ),
        )

        assertEquals(
            AppOutcome.Success(
                ValidatedTaskInput(
                    title = maxTitle,
                    description = maxDescription,
                    priority = TaskPriority.HIGH,
                    status = TaskStatus.IN_PROGRESS,
                    dueDate = LocalDate.of(2026, 12, 24),
                ),
            ),
            result,
        )
    }

    @Test
    fun `FR-005 US3 SC-004 rejects title exceeding 120 Unicode code points`() {
        val overLimit = "a".repeat(121)

        val result = validator.validateDraft(TaskDraft(title = overLimit))

        assertEquals(
            AppOutcome.Failure(TaskError.Validation.TitleTooLong(maxLength = 120, actualLength = 121)),
            result,
        )
    }

    @Test
    fun `FR-005 US3 SC-004 rejects description exceeding 2000 Unicode code points`() {
        val overLimit = "b".repeat(2_001)

        val result = validator.validateDraft(
            TaskDraft(
                title = "Valid title",
                description = overLimit,
            ),
        )

        assertEquals(
            AppOutcome.Failure(
                TaskError.Validation.DescriptionTooLong(maxLength = 2_000, actualLength = 2_001),
            ),
            result,
        )
    }

    @Test
    fun `FR-005 US3 allows empty description`() {
        val result = validator.validateDraft(TaskDraft(title = "Inspect pump", description = "   "))

        assertEquals(
            AppOutcome.Success(
                ValidatedTaskInput(
                    title = "Inspect pump",
                    description = "",
                    priority = TaskPriority.MEDIUM,
                    status = TaskStatus.TODO,
                    dueDate = null,
                ),
            ),
            result,
        )
    }

    @Test
    fun `FR-005 FR-018 US3 parses valid raw input and rejects invalid status priority or date`() {
        val invalidPriority = validator.validateRawInput(
            TaskRawInput(title = "Check valve", priority = "URGENT", status = "TODO"),
        )
        val invalidStatus = validator.validateRawInput(
            TaskRawInput(title = "Check valve", priority = "HIGH", status = "ARCHIVED"),
        )
        val invalidDate = validator.validateRawInput(
            TaskRawInput(
                title = "Check valve",
                priority = "LOW",
                status = "COMPLETED",
                dueDate = "2026-02-30",
            ),
        )
        val validRaw = validator.validateRawInput(
            TaskRawInput(
                title = "Check valve",
                description = "Section 4",
                priority = " high ",
                status = "in_progress",
                dueDate = "2026-12-31",
            ),
        )

        assertEquals(AppOutcome.Failure(TaskError.Validation.InvalidPriority("URGENT")), invalidPriority)
        assertEquals(AppOutcome.Failure(TaskError.Validation.InvalidStatus("ARCHIVED")), invalidStatus)
        assertEquals(AppOutcome.Failure(TaskError.Validation.InvalidDueDate("2026-02-30")), invalidDate)
        assertEquals(
            AppOutcome.Success(
                ValidatedTaskInput(
                    title = "Check valve",
                    description = "Section 4",
                    priority = TaskPriority.HIGH,
                    status = TaskStatus.IN_PROGRESS,
                    dueDate = LocalDate.of(2026, 12, 31),
                ),
            ),
            validRaw,
        )
    }

    @Test
    fun `FR-005 FR-012 US3 validates owner scope task id and non-negative revision`() {
        assertEquals(AppOutcome.Success(OwnerScope.DeviceLocal), validator.validateOwnerScope(OwnerScope.DeviceLocal))
        assertEquals(
            AppOutcome.Success(OwnerScope.Account("user-1")),
            validator.validateOwnerScope(OwnerScope.Account(" user-1 ")),
        )
        assertEquals(
            AppOutcome.Failure(TaskError.Validation.InvalidOwnerScope),
            validator.validateOwnerScope(OwnerScope.Account("   ")),
        )
        assertEquals(AppOutcome.Failure(TaskError.Validation.InvalidTaskId), validator.validateTaskId(" "))
        assertEquals(AppOutcome.Success("task-1"), validator.validateTaskId(" task-1 "))
        assertEquals(
            AppOutcome.Failure(TaskError.Validation.InvalidRevision(-1L)),
            validator.validateRevision(-1L),
        )
        assertEquals(AppOutcome.Success(0L), validator.validateRevision(0L))
    }
}
