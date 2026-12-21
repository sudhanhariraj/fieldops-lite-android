package com.harid.fieldopslite.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Top-level Navigation 3 route key for the Dashboard start destination (`US1`, `FR-001`). */
@Serializable
data object DashboardKey : NavKey

/** Top-level Navigation 3 route key for the searchable/filterable Task List (`US2`, `US3`, `FR-002`). */
@Serializable
data object TaskListKey : NavKey

/** Top-level Navigation 3 route key for Settings (`US4`, `FR-009`). */
@Serializable
data object SettingsKey : NavKey

/** Secondary Navigation 3 route key for inspecting a single task (`FR-003`, `FR-008`). */
@Serializable
data class TaskDetailKey(val taskId: String) : NavKey

/** Secondary Navigation 3 route key for creating (`taskId == null`) or editing a task (`FR-003`, `FR-006`). */
@Serializable
data class TaskFormKey(val taskId: String? = null) : NavKey

/** Navigation 3 route key for Account management (hosted from Settings). */
@Serializable
data object AccountKey : NavKey

/** Navigation 3 route key for Synchronization Status (hosted from Settings). */
@Serializable
data object SyncStatusKey : NavKey

/** Navigation 3 route key for inspecting and resolving a single task conflict (`FR-001`–`FR-010`). */
@Serializable
data class ConflictResolutionKey(val taskId: String) : NavKey
