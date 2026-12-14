package com.harid.fieldopslite.feature.home.presentation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun contentState_displaysSubtitle() {
        val expectedSubtitle = composeTestRule.activity.getString(R.string.home_subtitle)

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                HomeScreen(
                    uiState = HomeUiState.Content(isReady = true),
                    onEvent = {},
                )
            }
        }

        composeTestRule.onNodeWithText(expectedSubtitle).assertIsDisplayed()
    }
}
