package com.harid.fieldopslite.feature.home.presentation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PlaceholderScreensTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun tasksPlaceholder_FR002_US1_displaysContentAndBackAction() {
        val activity = composeTestRule.activity
        val events = mutableListOf<PlaceholderDestinationUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TasksPlaceholderScreen(
                    uiState = PlaceholderDestinationUiState.Content(FoundationDestination.TASKS),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_tasks_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_tasks_description)).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_navigate_back)).performClick()

        assertEquals(listOf(PlaceholderDestinationUiEvent.NavigateBack), events)
    }

    @Test
    fun accountAndSyncPlaceholders_FR002_US1_displayDedicatedContent() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                AccountPlaceholderScreen(
                    uiState = PlaceholderDestinationUiState.Content(FoundationDestination.ACCOUNT),
                    onEvent = {},
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_account_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_account_description)).assertIsDisplayed()
    }

    @Test
    fun syncStatusPlaceholder_FR002_US1_displaysDedicatedContent() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                SyncStatusPlaceholderScreen(
                    uiState = PlaceholderDestinationUiState.Content(FoundationDestination.SYNC_STATUS),
                    onEvent = {},
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_sync_status_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_sync_status_description))
            .assertIsDisplayed()
    }

    @Test
    fun unavailableState_FR004_US3_SC004_offersTryAgainAndReturnToHome() {
        val activity = composeTestRule.activity
        val events = mutableListOf<PlaceholderDestinationUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TasksPlaceholderScreen(
                    uiState = PlaceholderDestinationUiState.Unavailable(R.string.destination_unavailable_message),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_unavailable_message))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_return_home)).performClick()

        assertEquals(
            listOf(
                PlaceholderDestinationUiEvent.Retry,
                PlaceholderDestinationUiEvent.ReturnToHome,
            ),
            events,
        )
    }

    @Test
    fun darkAndLargeFont_FR003_FR005_US2_SC003_keepsRecoveryActionsReachable() {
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
