package com.harid.fieldopslite.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FieldOpsThemeTokensTest {
    @Test
    fun `FR-001 FR-008 US1 SC-001 light and dark schemes define Cobalt-Blue brand and layered surface containers`() {
        assertEquals(Color(0xFF1D5BD6), LightFieldOpsColorScheme.primary)
        assertEquals(Color(0xFFA8C7FA), DarkFieldOpsColorScheme.primary)
        assertEquals(Color(0xFFF6F8FC), LightFieldOpsColorScheme.surface)
        assertEquals(Color(0xFF0F141A), DarkFieldOpsColorScheme.surface)

        assertNotEquals(
            LightFieldOpsColorScheme.surfaceContainerLowest,
            LightFieldOpsColorScheme.surfaceContainerLow,
        )
        assertNotEquals(
            LightFieldOpsColorScheme.surfaceContainerLow,
            LightFieldOpsColorScheme.surfaceContainerHigh,
        )
        assertNotEquals(
            DarkFieldOpsColorScheme.surfaceContainerLowest,
            DarkFieldOpsColorScheme.surfaceContainerHigh,
        )
    }

    @Test
    fun `FR-001 US1 SC-001 extended semantic colors separate todo, inProgress, completed, and overdue pairs`() {
        listOf(LightFieldOpsExtendedColors, DarkFieldOpsExtendedColors).forEach { palette ->
            assertNotEquals(palette.todoContainer, palette.onTodoContainer)
            assertNotEquals(palette.inProgressContainer, palette.onInProgressContainer)
            assertNotEquals(palette.completedContainer, palette.onCompletedContainer)
            assertNotEquals(palette.overdueContainer, palette.onOverdueContainer)
            assertNotEquals(palette.inProgressContainer, palette.completedContainer)
            assertNotEquals(palette.inProgressContainer, palette.overdueContainer)
            assertNotEquals(palette.completedContainer, palette.overdueContainer)
        }
    }

    @Test
    fun `FR-002 US1 SC-001 typography defines tabular numerals on numeric styles and shapes define rounded scale`() {
        assertEquals("tnum", FieldOpsTypography.displaySmall.fontFeatureSettings)
        assertEquals("tnum", FieldOpsTypography.headlineMedium.fontFeatureSettings)
        assertTrue(FieldOpsTypography.headlineSmall.fontSize > FieldOpsTypography.titleMedium.fontSize)
        assertTrue(FieldOpsTypography.titleMedium.fontSize > FieldOpsTypography.bodyMedium.fontSize)

        assertEquals(RoundedCornerShape(8.dp), FieldOpsShapes.extraSmall)
        assertEquals(RoundedCornerShape(10.dp), FieldOpsShapes.small)
        assertEquals(RoundedCornerShape(16.dp), FieldOpsShapes.medium)
        assertEquals(RoundedCornerShape(20.dp), FieldOpsShapes.large)
        assertEquals(RoundedCornerShape(28.dp), FieldOpsShapes.extraLarge)
    }
}
