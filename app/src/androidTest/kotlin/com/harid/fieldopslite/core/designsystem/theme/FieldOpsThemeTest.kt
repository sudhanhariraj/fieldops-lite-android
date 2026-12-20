package com.harid.fieldopslite.core.designsystem.theme

import androidx.activity.ComponentActivity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

class FieldOpsThemeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun lightAndDarkTheme_FR001_FR002_FR008_SC001_providesBrandColorsShapesAndExtendedTokens() {
        var lightPrimary: Color? = null
        var lightOverdueContainer: Color? = null
        var lightLargeShape: Any? = null
        var darkPrimary: Color? = null
        var darkInProgressContainer: Color? = null

        composeTestRule.setContent {
            FieldOpsLiteTheme(darkTheme = false) {
                lightPrimary = MaterialTheme.colorScheme.primary
                lightOverdueContainer = FieldOpsTheme.colors.overdueContainer
                lightLargeShape = MaterialTheme.shapes.large
            }
            FieldOpsLiteTheme(darkTheme = true) {
                darkPrimary = MaterialTheme.colorScheme.primary
                darkInProgressContainer = FieldOpsTheme.colors.inProgressContainer
            }
        }

        assertEquals(Color(0xFF1D5BD6), lightPrimary)
        assertEquals(Color(0xFFA8C7FA), darkPrimary)
        assertEquals(RoundedCornerShape(20.dp), lightLargeShape)
        assertNotEquals(lightOverdueContainer, darkInProgressContainer)
    }
}
