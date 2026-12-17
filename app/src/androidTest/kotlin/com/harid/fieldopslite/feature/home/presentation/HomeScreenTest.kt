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
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun contentState_FR001_FR002_US1_displaysSubtitleRefreshAndThreeDestinations() {
        val activity = composeTestRule.activity
        val recordedEvents = mutableListOf<HomeUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                HomeScreen(
                    uiState = HomeUiState.Content(
                        isReady = true,
                        destinations = listOf(
                            FoundationDestination.TASKS,
                            FoundationDestination.ACCOUNT,
                            FoundationDestination.SYNC_STATUS,
                        ),
                    ),
                    onEvent = recordedEvents::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.home_subtitle)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.home_refresh_action)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_tasks_title)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_account_title)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_sync_status_title)).performClick()

        assertEquals(
            listOf(
                HomeUiEvent.Refresh,
                HomeUiEvent.OpenDestination(FoundationDestination.TASKS),
                HomeUiEvent.OpenDestination(FoundationDestination.ACCOUNT),
                HomeUiEvent.OpenDestination(FoundationDestination.SYNC_STATUS),
            ),
            recordedEvents,
        )
    }

    @Test
    fun emptyAndErrorStates_FR001_FR006_displayRecoveryMessageAndRetry() {
        val activity = composeTestRule.activity
        val recordedEvents = mutableListOf<HomeUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                HomeScreen(
                    uiState = HomeUiState.Error(R.string.home_error_message),
                    onEvent = recordedEvents::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.home_error_message)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again)).performClick()
        assertEquals(listOf(HomeUiEvent.Retry), recordedEvents)
    }

    @Test
    fun emptyState_FR001_displaysEmptyMessage() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                HomeScreen(
                    uiState = HomeUiState.Empty,
                    onEvent = {},
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.home_empty_message)).assertIsDisplayed()
    }

    @Test
    fun darkAndLargeFont_FR003_FR005_US2_SC003_keepsDestinationsReachable() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    HomeScreen(
                        uiState = HomeUiState.Content(
                            isReady = true,
                            destinations = FoundationDestination.entries,
                        ),
                        onEvent = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.home_subtitle))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_sync_status_title))
            .performScrollTo()
            .assertIsDisplayed()
    }
}
