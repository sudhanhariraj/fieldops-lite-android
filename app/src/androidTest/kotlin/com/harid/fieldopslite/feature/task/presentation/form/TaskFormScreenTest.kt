package com.harid.fieldopslite.feature.task.presentation.form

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
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TaskFormScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun validationErrorsAndClearDueDate_FR006_US2_renderClearly() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskFormUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskFormScreen(
                    uiState = TaskFormUiState(
                        mode = TaskFormMode.CREATE,
                        title = "",
                        dueDate = LocalDate.of(2026, 12, 24),
                        titleError = UiText.Resource(R.string.error_blank_title),
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.error_blank_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_clear_due_date))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_save))
            .performScrollTo()
            .performClick()

        assertEquals(
            listOf(
                TaskFormUiEvent.DueDateChanged(null),
                TaskFormUiEvent.SaveClicked,
            ),
            events,
        )
    }

    @Test
    fun discardDialog_FR006_US2_offersKeepEditingAndDiscard() {
        val activity = composeTestRule.activity
        val events = mutableListOf<TaskFormUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                TaskFormScreen(
                    uiState = TaskFormUiState(
                        mode = TaskFormMode.CREATE,
                        title = "Unsaved work",
                        hasUnsavedChanges = true,
                        showDiscardDialog = true,
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_discard_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_keep_editing)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_discard)).performClick()

        assertEquals(
            listOf(
                TaskFormUiEvent.DismissDiscardDialog,
                TaskFormUiEvent.ConfirmDiscardAndNavigateBack,
            ),
            events,
        )
    }

    @Test
    fun darkAndLargeFont_FR011_SC005_keepsSaveButtonReachable() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    TaskFormScreen(
                        uiState = TaskFormUiState(mode = TaskFormMode.EDIT("t-1"), title = "Inspect pump"),
                        onEvent = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_save))
            .performScrollTo()
            .assertIsDisplayed()
    }
}
