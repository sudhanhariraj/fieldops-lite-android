package com.harid.fieldopslite.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light Cobalt-Blue HCT Tonal Palette
private val PrimaryLight = Color(0xFF1D5BD6)
private val OnPrimaryLight = Color(0xFFFFFFFF)
private val PrimaryContainerLight = Color(0xFFD8E2FF)
private val OnPrimaryContainerLight = Color(0xFF001A41)

private val SecondaryLight = Color(0xFF535E71)
private val OnSecondaryLight = Color(0xFFFFFFFF)
private val SecondaryContainerLight = Color(0xFFD7E2F9)
private val OnSecondaryContainerLight = Color(0xFF101B2C)

private val TertiaryLight = Color(0xFF0F6D4D)
private val OnTertiaryLight = Color(0xFFFFFFFF)
private val TertiaryContainerLight = Color(0xFFD1FAE5)
private val OnTertiaryContainerLight = Color(0xFF064E3B)

private val BackgroundLight = Color(0xFFF6F8FC)
private val OnBackgroundLight = Color(0xFF111827)
private val SurfaceLight = Color(0xFFF6F8FC)
private val OnSurfaceLight = Color(0xFF111827)
private val SurfaceVariantLight = Color(0xFFE1E7F0)
private val OnSurfaceVariantLight = Color(0xFF475569)

private val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
private val SurfaceContainerLowLight = Color(0xFFF0F4FA)
private val SurfaceContainerLight = Color(0xFFEBF0F8)
private val SurfaceContainerHighLight = Color(0xFFE4EBF5)
private val SurfaceContainerHighestLight = Color(0xFFDDE5F0)

private val OutlineLight = Color(0xFF747E8F)
private val OutlineVariantLight = Color(0xFFD5DEE9)

private val ErrorLight = Color(0xFFBA1A1A)
private val OnErrorLight = Color(0xFFFFFFFF)
private val ErrorContainerLight = Color(0xFFFFDAD6)
private val OnErrorContainerLight = Color(0xFF410002)

// Dark Cobalt-Blue HCT Tonal Palette
private val PrimaryDark = Color(0xFFA8C7FA)
private val OnPrimaryDark = Color(0xFF062E6F)
private val PrimaryContainerDark = Color(0xFF1E4287)
private val OnPrimaryContainerDark = Color(0xFFD8E2FF)

private val SecondaryDark = Color(0xFFBCC7DC)
private val OnSecondaryDark = Color(0xFF263141)
private val SecondaryContainerDark = Color(0xFF3C4758)
private val OnSecondaryContainerDark = Color(0xFFD7E2F9)

private val TertiaryDark = Color(0xFF7CE2B7)
private val OnTertiaryDark = Color(0xFF003825)
private val TertiaryContainerDark = Color(0xFF0E4431)
private val OnTertiaryContainerDark = Color(0xFFD1FAE5)

private val BackgroundDark = Color(0xFF0F141A)
private val OnBackgroundDark = Color(0xFFE6ECF4)
private val SurfaceDark = Color(0xFF0F141A)
private val OnSurfaceDark = Color(0xFFE6ECF4)
private val SurfaceVariantDark = Color(0xFF26313E)
private val OnSurfaceVariantDark = Color(0xFF9AA8BA)

private val SurfaceContainerLowestDark = Color(0xFF161D26)
private val SurfaceContainerLowDark = Color(0xFF182029)
private val SurfaceContainerDark = Color(0xFF1D2631)
private val SurfaceContainerHighDark = Color(0xFF25303E)
private val SurfaceContainerHighestDark = Color(0xFF2F3B4B)

private val OutlineDark = Color(0xFF8C98A8)
private val OutlineVariantDark = Color(0xFF2C3746)

private val ErrorDark = Color(0xFFFFB4AB)
private val OnErrorDark = Color(0xFF690005)
private val ErrorContainerDark = Color(0xFF7D1D1D)
private val OnErrorContainerDark = Color(0xFFFFDAD6)

val LightFieldOpsColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

val DarkFieldOpsColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

/** Semantic status and overdue color roles shared across FieldOps Lite components. */
@Immutable
data class FieldOpsExtendedColors(
    val todoContainer: Color,
    val onTodoContainer: Color,
    val inProgressContainer: Color,
    val onInProgressContainer: Color,
    val completedContainer: Color,
    val onCompletedContainer: Color,
    val overdueContainer: Color,
    val onOverdueContainer: Color,
)

val LightFieldOpsExtendedColors = FieldOpsExtendedColors(
    todoContainer = Color(0xFFE8EEF6),
    onTodoContainer = Color(0xFF334155),
    inProgressContainer = Color(0xFFD8E2FF),
    onInProgressContainer = Color(0xFF0B3C9E),
    completedContainer = Color(0xFFD1FAE5),
    onCompletedContainer = Color(0xFF065F46),
    overdueContainer = Color(0xFFFFDAD6),
    onOverdueContainer = Color(0xFF8C1D18),
)

val DarkFieldOpsExtendedColors = FieldOpsExtendedColors(
    todoContainer = Color(0xFF25303D),
    onTodoContainer = Color(0xFFCBD5E1),
    inProgressContainer = Color(0xFF1E4287),
    onInProgressContainer = Color(0xFFD8E2FF),
    completedContainer = Color(0xFF0E4431),
    onCompletedContainer = Color(0xFF8CE9C0),
    overdueContainer = Color(0xFF7D1D1D),
    onOverdueContainer = Color(0xFFFFDAD6),
)
