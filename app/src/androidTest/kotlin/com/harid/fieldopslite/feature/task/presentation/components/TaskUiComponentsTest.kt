package com.harid.fieldopslite.feature.task.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TaskUiComponentsTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun taskSummaryCard_FR004_US2_SC002_rendersStatusOverdueAndHandlesQuickToggleWithoutCardClick() {
        val activity = composeTestRule.activity
        val interactions = mutableListOf<String>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                Column {
                    TaskSummaryCard(
                        task = TaskListItemUiModel(
                            id = "t-1",
                            title = "Inspect generator meter",
                            description = "Check substation",
                            priority = TaskPriority.HIGH,
                            status = TaskStatus.TODO,
                            dueDateText = "2026-12-16",
                            isOverdue = true,
                        ),
                        onClick = { interactions.add("card-1") },
                        onStatusToggle = { interactions.add("toggle-1") },
                    )
                    TaskSummaryCard(
                        task = TaskListItemUiModel(
                            id = "t-2",
                            title = "Replace coolant filter",
                            description = "Turbine bay",
                            priority = TaskPriority.MEDIUM,
                            status = TaskStatus.IN_PROGRESS,
                            dueDateText = "2026-12-20",
                            isOverdue = false,
                        ),
                        onClick = { interactions.add("card-2") },
                        onStatusToggle = { interactions.add("toggle-2") },
                    )
                    TaskSummaryCard(
                        task = TaskListItemUiModel(
                            id = "t-3",
                            title = "Calibrate pressure valve",
                            description = "",
                            priority = TaskPriority.LOW,
                            status = TaskStatus.COMPLETED,
                            dueDateText = "2026-12-24",
                            isOverdue = false,
                        ),
                        onClick = { interactions.add("card-3") },
                        onStatusToggle = { interactions.add("toggle-3") },
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.badge_overdue)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.status_in_progress)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.status_completed)).assertIsDisplayed()

        val toggleTodo = composeTestRule.onNodeWithContentDescription(
            activity.getString(R.string.cd_status_toggle_todo),
        )
        toggleTodo.assertWidthIsAtLeast(48.dp)
        toggleTodo.assertHeightIsAtLeast(48.dp)
        toggleTodo.performClick()

        composeTestRule.onNodeWithText("Inspect generator meter").performClick()

        assertEquals(listOf("toggle-1", "card-1"), interactions)
    }

    @Test
    fun centeredStatusMessageAndDarkLargeFont_FR005_FR007_US2_SC005_displaysIconAndAction() {
        val activity = composeTestRule.activity
        var clicked = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    CenteredStatusMessage(
                        title = activity.getString(R.string.dashboard_empty_title),
                        message = activity.getString(R.string.dashboard_empty_message),
                        iconResId = R.drawable.ic_tasks,
                        actionLabel = activity.getString(R.string.dashboard_quick_create),
                        onAction = { clicked++ },
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_empty_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_quick_create)).performClick()
        assertEquals(1, clicked)
    }
}
