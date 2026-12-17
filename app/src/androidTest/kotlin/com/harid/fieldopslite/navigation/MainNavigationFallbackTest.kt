package com.harid.fieldopslite.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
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
    fun unknownDestinationFallback_FR004_US3_SC004_retriesWithoutDuplicatesAndReturnsHome() {
        val activity = composeTestRule.activity
        val backStack = mutableStateListOf<NavKey>(HomeKey, UnknownRouteKey)

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                MainNavigation(
                    backStack = backStack,
                    homeContent = { Text(text = "Home Root") },
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_unavailable_message))
            .assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again)).performClick()
        assertEquals(listOf<NavKey>(HomeKey, UnknownRouteKey), backStack.toList())

        composeTestRule.onNodeWithText(activity.getString(R.string.action_return_home)).performClick()
        assertEquals(listOf<NavKey>(HomeKey), backStack.toList())
        composeTestRule.onNodeWithText("Home Root").assertIsDisplayed()
    }
}
