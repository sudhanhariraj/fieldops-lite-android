package com.harid.fieldopslite.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Pure-Kotlin navigation state controller managing top-level stacks and secondary routes
 * without tying navigation mutations to Composables.
 */
class AppNavigator(
    private val startRoute: NavKey,
    private val topLevelRoutes: Set<NavKey>,
    private val getTopLevelRoute: () -> NavKey,
    private val setTopLevelRoute: (NavKey) -> Unit,
    private val backStacks: Map<NavKey, MutableList<NavKey>>,
) {
    val currentTopLevelRoute: NavKey
        get() = getTopLevelRoute()

    val currentBackStack: List<NavKey>
        get() = activeStack()

    val isTopLevelDestinationActive: Boolean
        get() = activeStack().lastOrNull() in topLevelRoutes

    fun navigateTo(destination: NavKey) {
        if (destination in topLevelRoutes) {
            setTopLevelRoute(destination)
            return
        }
        val stack = activeStack()
        if (stack.lastOrNull() != destination) {
            stack.add(destination)
        }
    }

    fun navigateBack(): Boolean {
        val stack = activeStack()
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            return true
        }
        if (currentTopLevelRoute != startRoute) {
            setTopLevelRoute(startRoute)
            return true
        }
        return false
    }

    fun returnToDashboard() {
        val startStack = backStacks[startRoute]
        if (startStack != null) {
            startStack.clear()
            startStack.add(startRoute)
        }
        setTopLevelRoute(startRoute)
    }

    fun activeTopLevelKeys(): List<NavKey> = if (currentTopLevelRoute == startRoute) {
        listOf(startRoute)
    } else {
        listOf(startRoute, currentTopLevelRoute)
    }

    private fun activeStack(): MutableList<NavKey> = backStacks[currentTopLevelRoute]
        ?: backStacks[startRoute]
        ?: error("Missing navigation stack for $currentTopLevelRoute")
}
