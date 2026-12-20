package com.harid.fieldopslite.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainNavigationFallbackTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Serializable
    private data object UnknownRouteKey : NavKey

    @Test
    fun unknownDestinationFallback_FR001_retriesWithoutDuplicatesAndReturnsToDashboard() {
        val activity = composeTestRule.activity
        lateinit var capturedDashboardStack: List<NavKey>

        composeTestRule.setContent {
            val dashboardStack = rememberNavBackStack(DashboardKey, UnknownRouteKey)
            val taskListStack = rememberNavBackStack(TaskListKey)
            val settingsStack = rememberNavBackStack(SettingsKey)
            capturedDashboardStack = dashboardStack

            FieldOpsLiteTheme {
                MainNavigation(
                    initialTopLevelRoute = DashboardKey,
                    backStacks = mapOf(
                        DashboardKey to dashboardStack,
                        TaskListKey to taskListStack,
                        SettingsKey to settingsStack,
                    ),
                    dashboardContent = { _, _, _ -> Text(text = "Dashboard Root") },
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_unavailable_message))
            .assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again)).performClick()
        assertEquals(listOf<NavKey>(DashboardKey, UnknownRouteKey), capturedDashboardStack.toList())

        composeTestRule.onNodeWithText(activity.getString(R.string.action_return_home)).performClick()
        assertEquals(listOf<NavKey>(DashboardKey), capturedDashboardStack.toList())
        composeTestRule.onNodeWithText("Dashboard Root").assertIsDisplayed()
    }
}
