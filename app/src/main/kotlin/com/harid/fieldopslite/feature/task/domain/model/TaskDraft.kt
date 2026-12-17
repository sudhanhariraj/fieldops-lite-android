package com.harid.fieldopslite.feature.task.domain.model

import java.time.LocalDate

/** Typed domain payload for creating or updating a task. */
data class TaskDraft(
    val title: String,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val status: TaskStatus = TaskStatus.TODO,
    val dueDate: LocalDate? = null,
)

/** Unvalidated raw input accepted at domain boundaries for strict domain parsing. */
data class TaskRawInput(
    val title: String,
    val description: String = "",
    val priority: String,
    val status: String,
    val dueDate: String? = null,
)
