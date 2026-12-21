package com.harid.fieldopslite.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppNavigatorTest {
    @Serializable
    private data object UnknownTestKey : NavKey

    private fun createNavigator(
        startRoute: NavKey = DashboardKey,
        topLevelRoutes: Set<NavKey> = setOf(DashboardKey, TaskListKey, SettingsKey),
    ): AppNavigator {
        var activeTopLevel = startRoute
        val stacks = topLevelRoutes.associateWith { mutableListOf(it) }
        return AppNavigator(
            startRoute = startRoute,
            topLevelRoutes = topLevelRoutes,
            getTopLevelRoute = { activeTopLevel },
            setTopLevelRoute = { activeTopLevel = it },
            backStacks = stacks,
        )
    }

    @Test
    fun `FR-001 FR-009 US1 US4 navigateTo switches top-level tabs and preserves per-tab stacks`() {
        val navigator = createNavigator()

        navigator.navigateTo(TaskListKey)
        assertEquals(TaskListKey, navigator.currentTopLevelRoute)
        assertTrue(navigator.isTopLevelDestinationActive)

        navigator.navigateTo(TaskDetailKey("task-1"))
        assertFalse(navigator.isTopLevelDestinationActive)

        navigator.navigateTo(SettingsKey)
        assertEquals(SettingsKey, navigator.currentTopLevelRoute)
        assertTrue(navigator.isTopLevelDestinationActive)

        navigator.navigateTo(TaskListKey)
        assertEquals(listOf<NavKey>(TaskListKey, TaskDetailKey("task-1")), navigator.currentBackStack)
        assertFalse(navigator.isTopLevelDestinationActive)
    }

    @Test
    fun `FR-002 US2 navigateTo suppresses duplicate consecutive secondary destinations`() {
        val navigator = createNavigator()

        navigator.navigateTo(TaskDetailKey("task-1"))
        navigator.navigateTo(TaskDetailKey("task-1"))

        assertEquals(listOf<NavKey>(DashboardKey, TaskDetailKey("task-1")), navigator.currentBackStack)
    }

    @Test
    fun `FR-001 US1 navigateBack pops secondary entry then returns through DashboardKey root`() {
        val navigator = createNavigator()

        navigator.navigateTo(SettingsKey)
        val syncRoute: NavKey = SyncStatusKey
        navigator.navigateTo(syncRoute)
        val conflictRoute: NavKey = ConflictResolutionKey("task-1")
        navigator.navigateTo(conflictRoute)

        assertTrue(navigator.navigateBack())
        assertEquals(listOf<NavKey>(SettingsKey, SyncStatusKey), navigator.currentBackStack)

        assertTrue(navigator.navigateBack())
        assertEquals(listOf<NavKey>(SettingsKey), navigator.currentBackStack)
        assertEquals(SettingsKey, navigator.currentTopLevelRoute)

        assertTrue(navigator.navigateBack())
        assertEquals(DashboardKey, navigator.currentTopLevelRoute)

        assertFalse(navigator.navigateBack())
        assertEquals(listOf<NavKey>(DashboardKey), navigator.currentBackStack)
    }

    @Test
    fun `FR-001 returnToDashboard clears active stack and returns to DashboardKey`() {
        val navigator = createNavigator()

        navigator.navigateTo(TaskListKey)
        navigator.navigateTo(UnknownTestKey)

        navigator.returnToDashboard()

        assertEquals(DashboardKey, navigator.currentTopLevelRoute)
        assertEquals(listOf<NavKey>(DashboardKey), navigator.currentBackStack)
    }
}
