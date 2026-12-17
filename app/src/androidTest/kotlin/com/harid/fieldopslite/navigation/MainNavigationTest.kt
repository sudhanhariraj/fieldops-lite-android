package com.harid.fieldopslite.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import com.harid.fieldopslite.MainActivity
import com.harid.fieldopslite.R
import org.junit.Rule
import org.junit.Test

class MainNavigationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun cleanLaunch_FR001_US1_SC001_showsStartingScreenAndDestinations() {
        val activity = composeTestRule.activity

        composeTestRule.onNodeWithText(activity.getString(R.string.home_subtitle)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_tasks_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_account_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_sync_status_title)).assertIsDisplayed()
    }

    @Test
    fun forwardAndTopBarBack_FR002_US1_SC002_navigatesThroughAllDestinations() {
        val activity = composeTestRule.activity
        val destinations = listOf(
            R.string.destination_tasks_title to R.string.destination_tasks_description,
            R.string.destination_account_title to R.string.destination_account_description,
            R.string.destination_sync_status_title to R.string.destination_sync_status_description,
        )

        destinations.forEach { (titleResId, descriptionResId) ->
            composeTestRule.onNodeWithText(activity.getString(titleResId))
                .performScrollTo()
                .performClick()
            composeTestRule.onNodeWithText(activity.getString(descriptionResId)).assertIsDisplayed()

            composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_navigate_back))
                .performClick()
            composeTestRule.onNodeWithText(activity.getString(R.string.home_subtitle)).assertIsDisplayed()
        }
    }

    @Test
    fun systemBack_FR002_US1_returnsToHomeFromPlaceholderDestination() {
        val activity = composeTestRule.activity

        composeTestRule.onNodeWithText(activity.getString(R.string.destination_tasks_title))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.destination_tasks_description))
            .assertIsDisplayed()

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(activity.getString(R.string.home_subtitle)).assertIsDisplayed()
    }
}
