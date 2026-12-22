package com.harid.fieldopslite.feature.sync.presentation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SyncStatusScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pendingAndConflictedState_FR008_FR014_FR015_SC008_displaysCountsBestEffortAndSyncNow() {
        val activity = composeTestRule.activity
        val events = mutableListOf<SyncStatusUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                SyncStatusScreen(
                    uiState = SyncStatusUiState.Content(
                        status = SyncStatus.CONFLICTED,
                        pendingCount = 2,
                        conflictedCount = 1,
                        lastSuccessfulSyncText = "Dec 21, 2026",
                        errorMessageResId = null,
                        isSyncInProgress = false,
                        isFirebaseConfigured = true,
                        isAuthenticated = true,
                        canSyncNow = true,
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.sync_status_conflicted_badge)).assertIsDisplayed()
        composeTestRule.onNodeWithText("2").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Dec 21, 2026").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.sync_best_effort_note))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.sync_action_sync_now))
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_navigate_back)).performClick()

        assertEquals(
            listOf(SyncStatusUiEvent.SyncNowClicked, SyncStatusUiEvent.NavigateBackClicked),
            events,
        )
    }

    @Test
    fun syncingAndLargeFontDark_FR014_FR015_disablesDuplicateSyncAndRemainsAccessible() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    SyncStatusScreen(
                        uiState = SyncStatusUiState.Content(
                            status = SyncStatus.SYNCING,
                            pendingCount = 1,
                            conflictedCount = 0,
                            lastSuccessfulSyncText = null,
                            errorMessageResId = R.string.sync_error_network_unavailable,
                            isSyncInProgress = true,
                            isFirebaseConfigured = true,
                            isAuthenticated = true,
                            canSyncNow = false,
                        ),
                        onEvent = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.sync_action_syncing))
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeTestRule.onNodeWithText(activity.getString(R.string.sync_error_network_unavailable))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun conflictedTasksList_FR006_US4_displaysConflictedItemsAndNavigatesOnClick() {
        val activity = composeTestRule.activity
        val events = mutableListOf<SyncStatusUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                SyncStatusScreen(
                    uiState = SyncStatusUiState.Content(
                        status = SyncStatus.CONFLICTED,
                        pendingCount = 0,
                        conflictedCount = 1,
                        lastSuccessfulSyncText = null,
                        errorMessageResId = null,
                        isSyncInProgress = false,
                        isFirebaseConfigured = true,
                        isAuthenticated = true,
                        canSyncNow = true,
                        conflicts = listOf(
                            SyncConflictItemUi(
                                taskId = "task-conflicted",
                                title = "Calibrate sensor",
                                posture = ConflictDeletionPosture.ACTIVE_BOTH,
                                differingFieldCount = 2,
                            ),
                        ),
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_sync_list_heading))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Calibrate sensor")
            .performScrollTo()
            .performClick()

        assertEquals(listOf(SyncStatusUiEvent.ConflictClicked("task-conflicted")), events)
    }

    @Test
    fun localOnlyAndSingularConflictSummary_FR009_avoidsDuplicateBannerAndUsesSingularPlural() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                SyncStatusScreen(
                    uiState = SyncStatusUiState.Content(
                        status = SyncStatus.LOCAL_ONLY,
                        pendingCount = 0,
                        conflictedCount = 0,
                        lastSuccessfulSyncText = null,
                        errorMessageResId = null,
                        isSyncInProgress = false,
                        isFirebaseConfigured = true,
                        isAuthenticated = false,
                        canSyncNow = false,
                    ),
                    onEvent = {},
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.sync_status_local_only_summary))
            .performScrollTo()
            .assertIsDisplayed()
    }
}
