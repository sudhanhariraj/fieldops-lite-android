package com.harid.fieldopslite.feature.task.presentation.dashboard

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
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DashboardScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun contentState_FR001_US1_SC002_displaysCountsUpcomingOverdueAndTriggersActions() {
        val activity = composeTestRule.activity
        val recordedEvents = mutableListOf<DashboardUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        summary = DashboardSummaryUiModel(
                            totalCount = 6,
                            todoCount = 3,
                            inProgressCount = 2,
                            completedCount = 1,
                            upcomingTasks = listOf(
                                TaskListItemUiModel(
                                    id = "t-1",
                                    title = "Valve inspection",
                                    description = "Sector 4",
                                    priority = TaskPriority.HIGH,
                                    status = TaskStatus.TODO,
                                    dueDateText = "2026-12-16",
                                    isOverdue = true,
                                ),
                            ),
                        ),
                    ),
                    onEvent = recordedEvents::add,
                )
            }
        }

        composeTestRule.onNodeWithText("6").assertIsDisplayed()
        composeTestRule.onNodeWithText("Valve inspection").assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.badge_overdue)).assertIsDisplayed()

        composeTestRule.onNodeWithText("Valve inspection").performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_view_all_tasks)).performClick()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.dashboard_quick_create)).performClick()

        assertEquals(
            listOf(
                DashboardUiEvent.OpenTaskClicked("t-1"),
                DashboardUiEvent.ViewAllTasksClicked,
                DashboardUiEvent.CreateTaskClicked,
            ),
            recordedEvents,
        )
    }

    @Test
    fun emptyState_FR001_FR005_US1_explainsFirstTaskCreation() {
        val activity = composeTestRule.activity
        val events = mutableListOf<DashboardUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Empty,
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_empty_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_empty_message)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_quick_create)).performClick()

        assertEquals(listOf(DashboardUiEvent.CreateTaskClicked), events)
    }

    @Test
    fun errorState_FR005_US1_offersRetry() {
        val activity = composeTestRule.activity
        val events = mutableListOf<DashboardUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Error(R.string.dashboard_error_message),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_error_message)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again)).performClick()

        assertEquals(listOf(DashboardUiEvent.Retry), events)
    }

    @Test
    fun darkAndLargeFont_FR011_SC005_keepsPrimaryControlsReachable() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    DashboardScreen(
                        uiState = DashboardUiState.Content(
                            summary = DashboardSummaryUiModel(
                                totalCount = 1,
                                todoCount = 1,
                                inProgressCount = 0,
                                completedCount = 0,
                                upcomingTasks = emptyList(),
                            ),
                        ),
                        onEvent = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_no_upcoming_message))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun overdueStripAndQuickStatus_FR001_US1_showsOverdueStripNavigatesAndTogglesTaskStatus() {
        val activity = composeTestRule.activity
        val recordedEvents = mutableListOf<DashboardUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        summary = DashboardSummaryUiModel(
                            totalCount = 4,
                            todoCount = 2,
                            inProgressCount = 1,
                            completedCount = 1,
                            overdueCount = 2,
                            upcomingTasks = listOf(
                                TaskListItemUiModel(
                                    id = "t-1",
                                    title = "Check breaker",
                                    description = "Bay 2",
                                    priority = TaskPriority.HIGH,
                                    status = TaskStatus.TODO,
                                    dueDateText = "2026-12-16",
                                    isOverdue = true,
                                ),
                            ),
                        ),
                    ),
                    onEvent = recordedEvents::add,
                )
            }
        }

        val overdueBannerText = activity.resources.getQuantityString(
            R.plurals.dashboard_overdue_attention,
            2,
            2,
        )
        composeTestRule.onNodeWithText(overdueBannerText).assertIsDisplayed().performClick()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_status_toggle_todo))
            .performClick()

        assertEquals(
            listOf(
                DashboardUiEvent.ViewAllTasksClicked,
                DashboardUiEvent.ChangeTaskStatus("t-1", TaskStatus.IN_PROGRESS),
            ),
            recordedEvents,
        )
    }

    @Test
    fun zeroOverdue_FR001_US1_omitsOverdueHighlightStrip() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        summary = DashboardSummaryUiModel(
                            totalCount = 2,
                            todoCount = 1,
                            inProgressCount = 1,
                            completedCount = 0,
                            overdueCount = 0,
                            upcomingTasks = emptyList(),
                        ),
                    ),
                    onEvent = {},
                )
            }
        }

        val bannerText = activity.resources.getQuantityString(
            R.plurals.dashboard_overdue_attention,
            0,
            0,
        )
        composeTestRule.onNodeWithText(bannerText).assertDoesNotExist()
    }

    @Test
    fun singularSyncBadges_FR009_displaysProperSingularPlurals() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Loading,
                    onEvent = {},
                    syncBadge = DashboardSyncBadgeUi.Conflicted(1),
                )
            }
        }

        val expectedBadge = activity.resources.getQuantityString(
            R.plurals.dashboard_badge_conflicted,
            1,
            1,
        )
        composeTestRule.onNodeWithText(expectedBadge).assertIsDisplayed()
    }
}
