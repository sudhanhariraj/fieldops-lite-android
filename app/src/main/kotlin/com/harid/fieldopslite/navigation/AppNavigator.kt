package com.harid.fieldopslite.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Pure-Kotlin back-stack controller separating navigation state mutations from Composables.
 */
class AppNavigator(
    private val backStack: MutableList<NavKey>,
) {
    fun navigateTo(destination: NavKey) {
        if (backStack.lastOrNull() != destination) {
            backStack.add(destination)
        }
    }

    fun navigateBack(): Boolean {
        if (backStack.size <= 1) {
            return false
        }
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    fun returnToHome() {
        val homeIndex = backStack.indexOf(HomeKey)
        if (homeIndex == -1) {
            backStack.clear()
            backStack.add(HomeKey)
            return
        }
        while (backStack.size > homeIndex + 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }
}
