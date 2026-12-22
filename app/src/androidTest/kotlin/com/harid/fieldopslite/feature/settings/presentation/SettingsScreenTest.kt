package com.harid.fieldopslite.feature.settings.presentation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun contentState_FR004_FR009_US4_showsSystemAppearanceLiveAccountStatusSyncPlaceholderAndAppInfo() {
        val activity = composeTestRule.activity
        val events = mutableListOf<SettingsUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                SettingsScreen(
                    uiState = SettingsUiState.Content(
                        appInfo = AppInfo(appName = "FieldOps Lite", versionName = "1.0", versionCode = 1L),
                        appearanceSummaryResId = R.string.settings_appearance_system,
                        accountStatus = AccountStatusUi.SignedIn("worker@fieldops.com"),
                        syncStatus = SyncStatusUi.Pending(2),
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.settings_appearance_system)).assertIsDisplayed()
        composeTestRule.onAllNodesWithText(activity.getString(R.string.sync_status_pending_badge))
            .assertCountEquals(1)
        composeTestRule.onNodeWithText(activity.getString(R.string.settings_account_signed_in_badge))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("worker@fieldops.com")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithText(
            activity.resources.getQuantityString(R.plurals.settings_sync_pending, 2, 2),
        )
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithText("1.0").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.settings_storage_mode_local))
            .performScrollTo()
            .assertIsDisplayed()

        assertEquals(
            listOf(
                SettingsUiEvent.OpenAccount,
                SettingsUiEvent.OpenSyncStatus,
            ),
            events,
        )
    }

    @Test
    fun errorAndDarkLargeFont_FR005_FR011_SC005_staysAccessible() {
        val activity = composeTestRule.activity
        val events = mutableListOf<SettingsUiEvent>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    SettingsScreen(
                        uiState = SettingsUiState.Error(R.string.settings_error_message),
                        onEvent = events::add,
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.settings_error_message)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_try_again)).performClick()
        assertEquals(listOf(SettingsUiEvent.Retry), events)
    }
}
