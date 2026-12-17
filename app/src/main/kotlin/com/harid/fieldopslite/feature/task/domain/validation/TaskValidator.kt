package com.harid.fieldopslite.feature.task.domain.validation

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskRawInput
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import javax.inject.Inject

/** Normalized, domain-validated task payload ready for persistence. */
data class ValidatedTaskInput(
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val status: TaskStatus,
    val dueDate: LocalDate?,
)

/** Pure Kotlin domain validator enforcing field, owner, and format rules (`FR-005`, `FR-018`). */
class TaskValidator
@Inject
constructor() {
    fun validateOwnerScope(ownerScope: OwnerScope): AppOutcome<OwnerScope, TaskError.Validation> = when (ownerScope) {
        OwnerScope.DeviceLocal -> AppOutcome.Success(OwnerScope.DeviceLocal)
        is OwnerScope.Account -> {
            val trimmed = ownerScope.accountId.trim()
            if (trimmed.isEmpty() || trimmed.any { it.isISOControl() }) {
                AppOutcome.Failure(TaskError.Validation.InvalidOwnerScope)
            } else {
                AppOutcome.Success(OwnerScope.Account(trimmed))
            }
        }
    }

    fun validateTaskId(taskId: String): AppOutcome<String, TaskError.Validation> {
        val trimmed = taskId.trim()
        return if (trimmed.isEmpty()) {
            AppOutcome.Failure(TaskError.Validation.InvalidTaskId)
        } else {
            AppOutcome.Success(trimmed)
        }
    }

    fun validateRevision(revision: Long): AppOutcome<Long, TaskError.Validation> = if (revision < 0L) {
        AppOutcome.Failure(TaskError.Validation.InvalidRevision(revision))
    } else {
        AppOutcome.Success(revision)
    }

    fun validateDraft(draft: TaskDraft): AppOutcome<ValidatedTaskInput, TaskError.Validation> {
        val normalizedTitle = draft.title.trim()
        if (normalizedTitle.isEmpty()) {
            return AppOutcome.Failure(TaskError.Validation.BlankTitle)
        }
        val titleCodePoints = normalizedTitle.codePointCount(0, normalizedTitle.length)
        if (titleCodePoints > MAX_TITLE_LENGTH) {
            return AppOutcome.Failure(
                TaskError.Validation.TitleTooLong(
                    maxLength = MAX_TITLE_LENGTH,
                    actualLength = titleCodePoints,
                ),
            )
        }

        val normalizedDescription = draft.description.trim()
        val descriptionCodePoints = normalizedDescription.codePointCount(0, normalizedDescription.length)
        if (descriptionCodePoints > MAX_DESCRIPTION_LENGTH) {
            return AppOutcome.Failure(
                TaskError.Validation.DescriptionTooLong(
                    maxLength = MAX_DESCRIPTION_LENGTH,
                    actualLength = descriptionCodePoints,
                ),
            )
        }

        return AppOutcome.Success(
            ValidatedTaskInput(
                title = normalizedTitle,
                description = normalizedDescription,
                priority = draft.priority,
                status = draft.status,
                dueDate = draft.dueDate,
            ),
        )
    }

    fun validateRawInput(raw: TaskRawInput): AppOutcome<ValidatedTaskInput, TaskError.Validation> {
        val priority = TaskPriority.entries.firstOrNull {
            it.name.equals(raw.priority.trim(), ignoreCase = true)
        } ?: return AppOutcome.Failure(TaskError.Validation.InvalidPriority(raw.priority))

        val status = TaskStatus.entries.firstOrNull {
            it.name.equals(raw.status.trim(), ignoreCase = true)
        } ?: return AppOutcome.Failure(TaskError.Validation.InvalidStatus(raw.status))

        val dueDate = parseDueDate(raw.dueDate)
        if (dueDate is AppOutcome.Failure) {
            return dueDate
        }

        return validateDraft(
            TaskDraft(
                title = raw.title,
                description = raw.description,
                priority = priority,
                status = status,
                dueDate = (dueDate as AppOutcome.Success).value,
            ),
        )
    }

    private fun parseDueDate(rawDueDate: String?): AppOutcome<LocalDate?, TaskError.Validation> {
        val trimmed = rawDueDate?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return AppOutcome.Success(null)
        }
        return try {
            val parsed = LocalDate.parse(trimmed, STRICT_ISO_DATE)
            AppOutcome.Success(parsed)
        } catch (_: DateTimeParseException) {
            AppOutcome.Failure(TaskError.Validation.InvalidDueDate(rawDueDate.orEmpty()))
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_DESCRIPTION_LENGTH = 2_000
        private val STRICT_ISO_DATE: DateTimeFormatter =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)
    }
}
