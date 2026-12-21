package com.harid.fieldopslite.feature.task.presentation.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TaskDetailScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun sampleUiModel() = TaskDetailUiModel(
        id = "t-1",
        title = "Inspect breaker",
        description = "Verify voltage reading",
        status = TaskStatus.TODO,
        priority = TaskPriority.HIGH,
        dueDateText = "2026-12-22",
        createdAtText = "2026-12-10 09:00",
        updatedAtText = "2026-12-12 14:15",
    )

    @Test
    fun contentState_FR003_FR008_US2_displaysAllMetadataAndTriggersStatusEditDelete() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskDetailUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskDetailScreen(
                    uiState = TaskDetailUiState.Content(task = sampleUiModel()),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText("Inspect breaker").assertIsDisplayed()
        composeTestRule.onNodeWithText("Verify voltage reading").assertIsDisplayed()
        composeTestRule.onNodeWithText("2026-12-22").assertIsDisplayed()
        composeTestRule.onNodeWithText("2026-12-10 09:00").assertIsDisplayed()
        composeTestRule.onNodeWithText("2026-12-12 14:15").assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.status_completed))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_detail_edit))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_detail_delete))
            .performScrollTo()
            .performClick()

        assertEquals(
            listOf(
                TaskDetailUiEvent.ChangeStatus(TaskStatus.COMPLETED),
                TaskDetailUiEvent.EditClicked,
                TaskDetailUiEvent.RequestDelete,
            ),
            events,
        )
    }

    @Test
    fun deleteConfirmationDialog_FR007_US2_showsConfirmAndCancel() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskDetailUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskDetailScreen(
                    uiState = TaskDetailUiState.Content(
                        task = sampleUiModel(),
                        showDeleteConfirmation = true,
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.task_detail_delete_title)).assertIsDisplayed()
        composeTestRule.onNode(hasText(activity.getString(R.string.action_cancel)) and hasAnyAncestor(isDialog()))
            .performClick()
        composeTestRule.onNode(hasText(activity.getString(R.string.action_delete)) and hasAnyAncestor(isDialog()))
            .performClick()

        assertEquals(
            listOf(
                TaskDetailUiEvent.DismissDeleteConfirmation,
                TaskDetailUiEvent.ConfirmDelete,
            ),
            events,
        )
    }

    @Test
    fun notFoundAndDarkLargeFont_FR005_FR011_SC005_staysAccessible() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    TaskDetailScreen(
                        uiState = TaskDetailUiState.NotFound(R.string.task_detail_not_found_message),
                        onEvent = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.task_detail_not_found_message))
            .assertIsDisplayed()
    }

    @Test
    fun overdueAndActionError_FR004_US4_displaysOverdueBadgeAndDismissesActionError() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskDetailUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskDetailScreen(
                    uiState = TaskDetailUiState.Content(
                        task = sampleUiModel().copy(isOverdue = true),
                        actionErrorResId = R.string.error_storage_failure,
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.badge_overdue)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.error_storage_failure)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_dismiss)).performClick()

        assertEquals(listOf(TaskDetailUiEvent.DismissActionError), events)
    }

    @Test
    fun conflictedBanner_FR006_US4_displaysConflictBannerAndTriggersResolve() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskDetailUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskDetailScreen(
                    uiState = TaskDetailUiState.Content(
                        task = sampleUiModel(),
                        isConflicted = true,
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_banner_title))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.conflict_action_resolve_conflict))
            .performScrollTo()
            .performClick()

        assertEquals(listOf(TaskDetailUiEvent.ResolveConflictClicked), events)
    }
}
