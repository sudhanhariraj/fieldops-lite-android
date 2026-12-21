package com.harid.fieldopslite.feature.home.presentation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PlaceholderScreensTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun unavailableState_FR005_offersTryAgainAndReturnToDashboard() {
        val activity = composeTestRule.activity
        var retries = 0
        var returnedHome = 0

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                UnavailableDestinationScreen(
                    onNavigateBack = {},
                    onRetry = { retries++ },
                    onReturnToHome = { returnedHome++ },
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_unavailable_message))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_return_home)).performClick()

        assertEquals(1, retries)
        assertEquals(1, returnedHome)
    }

    @Test
    fun darkAndLargeFont_FR011_SC005_keepsRecoveryActionsReachable() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    UnavailableDestinationScreen(
                        onNavigateBack = {},
                        onRetry = {},
                        onReturnToHome = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_return_home))
            .performScrollTo()
            .assertIsDisplayed()
    }
}
