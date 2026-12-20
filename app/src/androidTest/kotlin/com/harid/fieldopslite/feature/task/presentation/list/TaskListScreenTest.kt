package com.harid.fieldopslite.feature.task.presentation.list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.task.domain.model.SortDirection
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskSortOption
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TaskListScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun contentState_FR002_FR004_US3_supportsSearchFilterAndOpenTask() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskListUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskListScreen(
                    uiState = TaskListUiState(
                        isLoading = false,
                        tasks = listOf(
                            TaskListItemUiModel(
                                id = "t-1",
                                title = "Repair pump",
                                description = "North site",
                                priority = TaskPriority.HIGH,
                                status = TaskStatus.TODO,
                                dueDateText = "2026-12-20",
                            ),
                        ),
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText("Repair pump").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_search_placeholder))
            .performTextInput("valve")
        composeTestRule.onNode(
            hasText(activity.getString(R.string.status_todo)) and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
        ).performClick()

        assertTrue(events.contains(TaskListUiEvent.OpenTaskClicked("t-1")))
        assertTrue(events.any { it is TaskListUiEvent.SearchQueryChanged && it.query == "valve" })
        assertTrue(events.contains(TaskListUiEvent.ToggleStatusFilter(TaskStatus.TODO)))
    }

    @Test
    fun emptyVsNoResults_FR005_US3_showsDistinctMessagesAndClearAction() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskListUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskListScreen(
                    uiState = TaskListUiState(
                        isLoading = false,
                        criteria = TaskQuery(searchQuery = "missing"),
                        tasks = emptyList(),
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_no_results_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_clear_criteria)).performClick()

        assertEquals(listOf(TaskListUiEvent.ClearCriteria), events)
    }

    @Test
    fun emptyCollectionAndDarkLargeFont_FR005_FR011_SC005_remainsAccessible() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    TaskListScreen(
                        uiState = TaskListUiState(isLoading = false, tasks = emptyList()),
                        onEvent = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_empty_title)).assertIsDisplayed()
    }

    @Test
    fun sortOrderClearSearchAndQuickStatus_FR003_US2_showsCountSortMenuAndTogglesStatus() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskListUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskListScreen(
                    uiState = TaskListUiState(
                        isLoading = false,
                        criteria = TaskQuery(searchQuery = "pump"),
                        tasks = listOf(
                            TaskListItemUiModel(
                                id = "t-1",
                                title = "Inspect pump",
                                description = "Bay 1",
                                priority = TaskPriority.HIGH,
                                status = TaskStatus.TODO,
                                dueDateText = "2026-12-20",
                            ),
                        ),
                    ),
                    onEvent = events::add,
                )
            }
        }

        val countLabel = activity.resources.getQuantityString(R.plurals.task_list_count, 1, 1)
        composeTestRule.onNodeWithText(countLabel).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.task_list_clear_search))
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.sort_created_newest)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.sort_priority_high)).performClick()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_status_toggle_todo))
            .performClick()

        assertTrue(events.contains(TaskListUiEvent.SearchQueryChanged("")))
        assertTrue(
            events.contains(
                TaskListUiEvent.SelectSort(TaskSortOption.PRIORITY, SortDirection.DESCENDING),
            ),
        )
        assertTrue(
            events.contains(
                TaskListUiEvent.ChangeTaskStatus("t-1", TaskStatus.IN_PROGRESS),
            ),
        )
    }
}
