package com.harid.fieldopslite.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TopLevelNavigationShellTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun compactWidth_FR001_FR006_FR011_SC003_rendersNavigationBarAndSwitchesDestinations() {
        val activity = composeTestRule.activity
        val selected = mutableListOf<Any>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                Box(modifier = Modifier.size(width = 400.dp, height = 700.dp)) {
                    TopLevelNavigationShell(
                        selectedRoute = DashboardKey,
                        showTopLevelNavigation = true,
                        onSelectDestination = { selected.add(it) },
                    ) {
                        Text(text = "Compact Body")
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Compact Body").assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_dashboard)).assertIsSelected()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_tasks)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_settings)).performClick()

        assertEquals(listOf(TaskListKey, SettingsKey), selected)
    }

    @Test
    fun expandedWidthDarkLargeFont_FR001_FR006_FR011_SC003_rendersNavigationRailAndSwitchesDestinations() {
        val activity = composeTestRule.activity
        val selected = mutableListOf<Any>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    Box(modifier = Modifier.size(width = 800.dp, height = 600.dp)) {
                        TopLevelNavigationShell(
                            selectedRoute = TaskListKey,
                            showTopLevelNavigation = true,
                            onSelectDestination = { selected.add(it) },
                        ) {
                            Text(text = "Expanded Body")
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Expanded Body").assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_tasks)).assertIsSelected()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_dashboard)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_settings)).performClick()

        assertEquals(listOf(DashboardKey, SettingsKey), selected)
    }

    @Test
    fun secondaryRoute_FR001_hidesTopLevelNavigationChrome() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                Box(modifier = Modifier.size(width = 400.dp, height = 700.dp)) {
                    TopLevelNavigationShell(
                        selectedRoute = DashboardKey,
                        showTopLevelNavigation = false,
                        onSelectDestination = {},
                    ) {
                        Text(text = "Detail Body")
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Detail Body").assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_dashboard)).assertDoesNotExist()
    }
}
