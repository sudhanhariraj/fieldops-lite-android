package com.harid.fieldopslite.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalFieldOpsColors = staticCompositionLocalOf { LightFieldOpsExtendedColors }

/** Accessor for FieldOps Lite semantic colors not covered by Material 3 core roles. */
object FieldOpsTheme {
    val colors: FieldOpsExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFieldOpsColors.current
}

/** Root Material 3 theme for FieldOps Lite providing Cobalt-Blue tonal colors, shapes, and typography. */
@Composable
fun FieldOpsLiteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkFieldOpsColorScheme
        else -> LightFieldOpsColorScheme
    }
    val extendedColors = if (darkTheme) DarkFieldOpsExtendedColors else LightFieldOpsExtendedColors

    CompositionLocalProvider(LocalFieldOpsColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = FieldOpsShapes,
            typography = FieldOpsTypography,
            content = content,
        )
    }
}
