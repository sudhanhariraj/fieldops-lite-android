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

    @Test
    fun `FR-002 US1 SC-002 navigateTo appends destination when not already on top`() {
        val backStack = mutableListOf<NavKey>(HomeKey)
        val navigator = AppNavigator(backStack)

        navigator.navigateTo(TasksPlaceholderKey)

        assertEquals(listOf<NavKey>(HomeKey, TasksPlaceholderKey), backStack)
    }

    @Test
    fun `FR-004 US3 navigateTo avoids duplicate consecutive entries on rapid taps`() {
        val backStack = mutableListOf<NavKey>(HomeKey)
        val navigator = AppNavigator(backStack)

        navigator.navigateTo(AccountPlaceholderKey)
        navigator.navigateTo(AccountPlaceholderKey)

        assertEquals(listOf<NavKey>(HomeKey, AccountPlaceholderKey), backStack)
    }

    @Test
    fun `FR-002 US1 navigateBack pops non-root destination and preserves root HomeKey`() {
        val backStack = mutableListOf<NavKey>(HomeKey, SyncStatusPlaceholderKey)
        val navigator = AppNavigator(backStack)

        assertTrue(navigator.navigateBack())
        assertEquals(listOf<NavKey>(HomeKey), backStack)

        assertFalse(navigator.navigateBack())
        assertEquals(listOf<NavKey>(HomeKey), backStack)
    }

    @Test
    fun `FR-004 US3 SC-004 returnToHome resets stack cleanly to HomeKey`() {
        val backStack = mutableListOf<NavKey>(HomeKey, TasksPlaceholderKey, UnknownTestKey)
        val navigator = AppNavigator(backStack)

        navigator.returnToHome()

        assertEquals(listOf<NavKey>(HomeKey), backStack)
    }
}
