package com.harid.fieldopslite.feature.task.presentation.mapper

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.harid.fieldopslite.R
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** String-resource wrapper keeping ViewModels free of Android [android.content.Context] or [android.content.res.Resources]. */
@Immutable
sealed interface UiText {
    data class Resource(
        @param:StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Resource -> if (args.isEmpty()) {
        stringResource(resId)
    } else {
        stringResource(resId, *args.toTypedArray())
    }
}

/** Presentation summary model rendered on task lists and dashboard upcoming cards. */
@Immutable
data class TaskListItemUiModel(
    val id: String,
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val status: TaskStatus,
    val dueDateText: String?,
    val isOverdue: Boolean = false,
)

fun Task.toListItemUiModel(isOverdue: Boolean = false): TaskListItemUiModel = TaskListItemUiModel(
    id = id,
    title = title,
    description = description,
    priority = priority,
    status = status,
    dueDateText = dueDate?.let(::formatCalendarDate),
    isOverdue = isOverdue,
)

fun TaskError.toUiText(): UiText = when (this) {
    TaskError.Validation.BlankTitle -> UiText.Resource(R.string.error_blank_title)
    is TaskError.Validation.TitleTooLong ->
        UiText.Resource(R.string.error_title_too_long, listOf(maxLength, actualLength))
    is TaskError.Validation.DescriptionTooLong ->
        UiText.Resource(R.string.error_description_too_long, listOf(maxLength, actualLength))
    is TaskError.Validation.InvalidPriority -> UiText.Resource(R.string.error_invalid_priority)
    is TaskError.Validation.InvalidStatus -> UiText.Resource(R.string.error_invalid_status)
    is TaskError.Validation.InvalidDueDate -> UiText.Resource(R.string.error_invalid_due_date)
    TaskError.Validation.InvalidOwnerScope -> UiText.Resource(R.string.error_invalid_owner_scope)
    TaskError.Validation.InvalidTaskId -> UiText.Resource(R.string.error_invalid_task_id)
    is TaskError.Validation.InvalidRevision -> UiText.Resource(R.string.error_invalid_revision)
    is TaskError.NotFound -> UiText.Resource(R.string.error_task_not_found)
    TaskError.StorageFailure -> UiText.Resource(R.string.error_storage_failure)
}

@StringRes
fun TaskStatus.labelResId(): Int = when (this) {
    TaskStatus.TODO -> R.string.status_todo
    TaskStatus.IN_PROGRESS -> R.string.status_in_progress
    TaskStatus.COMPLETED -> R.string.status_completed
}

/** Advances task status along the 1-tap quick-status cycle (`To do` -> `In progress` -> `Completed` -> `To do`). */
fun TaskStatus.nextQuickStatus(): TaskStatus = when (this) {
    TaskStatus.TODO -> TaskStatus.IN_PROGRESS
    TaskStatus.IN_PROGRESS -> TaskStatus.COMPLETED
    TaskStatus.COMPLETED -> TaskStatus.TODO
}

@StringRes
fun TaskPriority.labelResId(): Int = when (this) {
    TaskPriority.LOW -> R.string.priority_low
    TaskPriority.MEDIUM -> R.string.priority_medium
    TaskPriority.HIGH -> R.string.priority_high
}

fun formatCalendarDate(date: LocalDate): String = DateTimeFormatter.ISO_LOCAL_DATE.format(date)

fun formatTimestamp(
    instant: Instant,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = TIMESTAMP_FORMATTER.format(instant.atZone(zoneId))

private val TIMESTAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
