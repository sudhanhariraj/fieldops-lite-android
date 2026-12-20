package com.harid.fieldopslite.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FieldOpsChromeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun topAppBarAndSectionCard_FR003_FR005_FR007_SC005_displaysTitleBadgeAndAccessibleBackAction() {
        val activity = composeTestRule.activity
        var backClicks = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                FieldOpsLiteTheme(darkTheme = true) {
                    FieldOpsSectionCard {
                        FieldOpsTopAppBar(
                            title = "Task details",
                            onNavigateBack = { backClicks++ },
                            trailingBadge = {
                                Text(text = activity.getString(R.string.badge_offline_ready))
                            },
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Task details").assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.badge_offline_ready)).assertIsDisplayed()
        val backButton = composeTestRule.onNodeWithContentDescription(
            activity.getString(R.string.cd_navigate_back),
        )
        backButton.assertWidthIsAtLeast(48.dp)
        backButton.assertHeightIsAtLeast(48.dp)
        backButton.performClick()

        assertEquals(1, backClicks)
    }

    @Test
    fun segmentedSelector_FR004_FR005_rendersOptionsWithTouchTargetAndInvokesSelection() {
        val selected = mutableListOf<String>()

        composeTestRule.setContent {
            FieldOpsLiteTheme {
                FieldOpsSegmentedSelector(
                    options = listOf("Low", "Medium", "High"),
                    selectedOption = "Medium",
                    onOptionSelected = { selected.add(it) },
                    optionLabel = { it },
                )
            }
        }

        val highSegment = composeTestRule.onNodeWithText("High")
        highSegment.assertIsDisplayed()
        highSegment.assertHeightIsAtLeast(48.dp)
        highSegment.performClick()

        assertEquals(listOf("High"), selected)
    }
}
