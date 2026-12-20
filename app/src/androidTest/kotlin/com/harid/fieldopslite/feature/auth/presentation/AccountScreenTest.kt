package com.harid.fieldopslite.feature.auth.presentation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AccountScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun signedOutAndUnconfigured_FR001_FR011_displaysUnconfiguredNoticeModeSwitchAndResetTrigger() {
        val activity = composeTestRule.activity
        val events = mutableListOf<AccountUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                AccountScreen(
                    uiState = AccountUiState(
                        isLoading = false,
                        isFirebaseConfigured = false,
                        session = AuthSession.Unauthenticated,
                        authMode = AccountAuthMode.SIGN_IN,
                        emailError = UiText.Resource(R.string.error_auth_invalid_email),
                    ),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.auth_unconfigured_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.error_auth_invalid_email)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.auth_mode_register))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.auth_forgot_password))
            .performScrollTo()
            .performClick()

        assertEquals(
            listOf(
                AccountUiEvent.SelectAuthMode(AccountAuthMode.REGISTER),
                AccountUiEvent.RequestResetPassword,
            ),
            events,
        )
    }

    @Test
    fun signedInWithPendingChanges_FR007_FR008_showsPendingWarningDialogAndConfirmSignOut() {
        val activity = composeTestRule.activity
        val events = mutableListOf<AccountUiEvent>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                AccountScreen(
                    uiState = AccountUiState(
                        isLoading = false,
                        isFirebaseConfigured = true,
                        session = AuthSession.Authenticated(
                            AccountIdentity("uid-a", "alice@fieldops.com"),
                        ),
                        pendingChangeCount = 2,
                        showPendingSignOutDialog = true,
                    ),
                    onEvent = events::add,
                )
            }
        }

        val pendingCountText = activity.resources.getQuantityString(R.plurals.auth_pending_changes_count, 2, 2)
        val warningText = activity.resources.getQuantityString(R.plurals.auth_sign_out_warning_message, 2, 2)
        composeTestRule.onNodeWithText("alice@fieldops.com").assertIsDisplayed()
        composeTestRule.onNodeWithText(pendingCountText).assertIsDisplayed()
        composeTestRule.onNodeWithText(warningText).assertIsDisplayed()

        composeTestRule.onNode(
            hasText(activity.getString(R.string.auth_action_sign_out)) and hasAnyAncestor(isDialog()),
        ).performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.action_cancel)).performClick()
        composeTestRule.onNode(
            hasText(activity.getString(R.string.auth_action_sign_out)) and !hasAnyAncestor(isDialog()),
        ).performClick()

        assertEquals(
            listOf(
                AccountUiEvent.ConfirmSignOut,
                AccountUiEvent.DismissSignOutDialog,
                AccountUiEvent.RequestSignOut,
            ),
            events,
        )
    }

    @Test
    fun expiredSessionDarkLargeFont_FR005_FR012_keepsSignInReachable() {
        val activity = composeTestRule.activity

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    AccountScreen(
                        uiState = AccountUiState(
                            isLoading = false,
                            isFirebaseConfigured = true,
                            session = AuthSession.SessionExpired("alice@fieldops.com"),
                            authMode = AccountAuthMode.SIGN_IN,
                        ),
                        onEvent = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(activity.getString(R.string.auth_session_expired_title))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onAllNodesWithText(activity.getString(R.string.auth_action_sign_in))
            .assertCountEquals(2)
            .onLast()
            .performScrollTo()
            .assertIsDisplayed()
    }
}
