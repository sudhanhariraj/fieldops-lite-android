package com.harid.fieldopslite.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Top-level Navigation 3 route key for the home destination. */
@Serializable
data object HomeKey : NavKey

/** Placeholder Navigation 3 route key for the Tasks destination. */
@Serializable
data object TasksPlaceholderKey : NavKey

/** Placeholder Navigation 3 route key for the Account destination. */
@Serializable
data object AccountPlaceholderKey : NavKey

/** Placeholder Navigation 3 route key for the Sync Status destination. */
@Serializable
data object SyncStatusPlaceholderKey : NavKey
