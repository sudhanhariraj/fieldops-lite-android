package com.harid.fieldopslite.feature.sync.presentation.conflict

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
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ConflictResolutionScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun activeContentState(
        posture: ConflictDeletionPosture = ConflictDeletionPosture.ACTIVE_BOTH,
        isEditing: Boolean = false,
    ) = ConflictResolutionUiState.Content(
        taskId = "t-1",
        posture = posture,
        localRevisionText = "v1",
        remoteRevisionText = "v3",
        localUpdatedAtText = "Dec 21, 9:00 AM",
        remoteUpdatedAtText = "Dec 21, 10:00 AM",
        detectedAtText = "Dec 21, 10:05 AM",
        fieldComparisons = listOf(
            ConflictFieldDiffUi(
                field = ConflictField.TITLE,
                labelResId = R.string.task_form_title_label,
                localValueText = "Local valve check",
                remoteValueText = "Remote valve check",
                isDifferent = true,
            ),
            ConflictFieldDiffUi(
                field = ConflictField.DESCRIPTION,
                labelResId = R.string.task_detail_description_label,
                localValueText = "Bring kit",
                remoteValueText = "Bring kit",
                isDifferent = false,
            ),
        ),
        manualDraft = ConflictManualDraftUi(
            isEditing = isEditing,
            title = "Local valve check",
            description = "Bring kit",
            priority = TaskPriority.HIGH,
            status = TaskStatus.IN_PROGRESS,
            dueDate = null,
        ),
    )

    @Test
    fun activeTwoWayConflict_FR001_FR002_SC001_displaysDiffsAndTriggersResolutionEvents() {
        val activity = composeTestRule.activity
        val events = mutableListOf<ConflictResolutionUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                ConflictResolutionScreen(
                    uiState = activeContentState(),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText("Local valve check").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Remote valve check").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_action_keep_local))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_action_accept_remote))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_action_manual_resolve))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_navigate_back)).performClick()

        assertEquals(
            listOf(
                ConflictResolutionUiEvent.KeepLocalClicked,
                ConflictResolutionUiEvent.AcceptRemoteClicked,
                ConflictResolutionUiEvent.StartManualResolveClicked,
                ConflictResolutionUiEvent.NavigateBackClicked,
            ),
            events,
        )
    }

    @Test
    fun remoteDeletedDarkLargeFont_FR004_FR010_displaysOnlyDeletionAndNewTaskActions() {
        val activity = composeTestRule.activity
        val events = mutableListOf<ConflictResolutionUiEvent>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    ConflictResolutionScreen(
                        uiState = activeContentState(posture = ConflictDeletionPosture.REMOTE_DELETED),
                        onEvent = events::add,
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_posture_remote_deleted_title))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_action_accept_deletion))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_action_save_as_new_task))
            .performScrollTo()
            .performClick()

        assertEquals(listOf(ConflictResolutionUiEvent.SaveAsNewTaskClicked), events)
    }
}
