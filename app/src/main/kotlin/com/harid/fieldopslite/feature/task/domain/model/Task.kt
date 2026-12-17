package com.harid.fieldopslite.feature.task.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * Pure Kotlin domain representation of a field task.
 *
 * [dueDate] is a calendar date (`YYYY-MM-DD`) without timezone shift, whereas [createdAt],
 * [updatedAt], and [deletedAt] are exact UTC [Instant] timestamps.
 */
data class Task(
    val id: String,
    val ownerScope: OwnerScope,
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val status: TaskStatus,
    val dueDate: LocalDate?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant?,
    val revision: Long,
)
