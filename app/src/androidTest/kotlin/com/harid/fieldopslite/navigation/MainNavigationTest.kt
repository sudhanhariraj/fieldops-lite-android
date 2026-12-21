package com.harid.fieldopslite.navigation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import com.google.firebase.FirebaseApp
import com.harid.fieldopslite.MainActivity
import com.harid.fieldopslite.R
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runners.MethodSorters

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class MainNavigationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun a_cleanLaunch_FR001_FR009_US1_US4_startsOnDashboardAndNavigatesTopLevelAndSettingsPlaceholders() {
        val activity = composeTestRule.activity

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(activity.getString(R.string.dashboard_empty_title))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_empty_title)).assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.nav_tasks)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_empty_title)).assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.nav_settings)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.settings_appearance_system)).assertIsDisplayed()

        val isFirebaseConfigured = FirebaseApp.getApps(activity).isNotEmpty()
        val expectedAccountSummary = if (isFirebaseConfigured) {
            activity.getString(R.string.settings_account_signed_out)
        } else {
            activity.getString(R.string.settings_account_unconfigured)
        }

        composeTestRule.onNodeWithText(expectedAccountSummary)
            .performScrollTo()
            .performClick()
        if (isFirebaseConfigured) {
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithText(activity.getString(R.string.auth_mode_sign_in))
                    .fetchSemanticsNodes().isNotEmpty()
            }
        } else {
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithText(activity.getString(R.string.auth_unconfigured_title))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithText(activity.getString(R.string.auth_unconfigured_title)).assertIsDisplayed()
        }

        // Switch between Sign in and Register modes cleanly
        composeTestRule.onNodeWithText(activity.getString(R.string.auth_mode_register))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.auth_confirm_password_label))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.auth_mode_sign_in))
            .performScrollTo()
            .performClick()

        // Open and dismiss Forgot password dialog
        composeTestRule.onNodeWithText(activity.getString(R.string.auth_forgot_password))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.auth_reset_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_cancel)).performClick()

        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_navigate_back)).performClick()

        val expectedSyncSummary = if (isFirebaseConfigured) {
            activity.getString(R.string.settings_sync_local_only)
        } else {
            activity.getString(R.string.settings_sync_unavailable)
        }
        composeTestRule.onNodeWithText(expectedSyncSummary)
            .performScrollTo()
            .performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(activity.getString(R.string.sync_action_sync_now))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(activity.getString(R.string.sync_best_effort_note))
            .performScrollTo()
            .assertIsDisplayed()
        Espresso.pressBack()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(activity.getString(R.string.settings_appearance_system)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_dashboard)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_empty_title)).assertIsDisplayed()
    }

    @Test
    fun b_endToEndCrudAndSearch_FR001_to_FR008_SC001_SC002_SC003_persistsAndCleansUp() {
        val activity = composeTestRule.activity

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(activity.getString(R.string.dashboard_quick_create))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_quick_create)).performClick()

        // Blank title validation check
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_save))
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.error_blank_title)).assertIsDisplayed()

        // Create valid task with quick priority, due date, and sticky Save CTA
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_title_label))
            .performTextInput("Replace valve")
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_description_label))
            .performTextInput("North substation")
        composeTestRule.onNodeWithText(activity.getString(R.string.priority_high))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_due_tomorrow))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_save))
            .assertIsDisplayed()
            .performClick()

        // Dashboard reflects new task count and supports 1-tap quick-status toggle
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(activity.getString(R.string.dashboard_overview_heading))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_overview_heading)).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_status_toggle_todo))
            .performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithContentDescription(activity.getString(R.string.cd_status_toggle_in_progress))
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Search, filter, and sort in Task List, then open details
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_tasks)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_search_placeholder))
            .performTextInput("substation")
        composeTestRule.onNode(
            hasText(activity.getString(R.string.status_in_progress)) and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
        ).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.sort_created_newest)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.sort_priority_high)).performClick()
        composeTestRule.onNodeWithText("Replace valve").assertIsDisplayed().performClick()

        // Change status & verify details (and confirm non-conflicted tasks hide conflict UI per US1)
        composeTestRule.onNodeWithText(activity.getString(R.string.status_completed))
            .performScrollTo()
            .performClick()
        org.junit.Assert.assertTrue(
            composeTestRule.onAllNodesWithText(activity.getString(R.string.conflict_action_resolve_conflict))
                .fetchSemanticsNodes().isEmpty(),
        )

        // Edit with unsaved-changes guard then save
        composeTestRule.onNodeWithText(activity.getString(R.string.task_detail_edit))
            .performScrollTo()
            .performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Replace valve").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_title_label))
            .performTextClearance()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_title_label))
            .performTextInput("Replaced valve")
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_navigate_back)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_discard_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_keep_editing)).performClick()
        Espresso.closeSoftKeyboard()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_form_save))
            .assertIsDisplayed()
            .performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(activity.getString(R.string.task_detail_delete))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Replaced valve").assertIsDisplayed()

        // Delete with confirmation
        composeTestRule.onNodeWithText(activity.getString(R.string.task_detail_delete))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_detail_delete_title)).assertIsDisplayed()
        composeTestRule.onNode(
            hasText(activity.getString(R.string.action_delete)) and hasAnyAncestor(isDialog()),
        ).performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(activity.getString(R.string.task_list_no_results_title))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_clear_criteria)).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.task_list_empty_title)).assertIsDisplayed()
    }
}
