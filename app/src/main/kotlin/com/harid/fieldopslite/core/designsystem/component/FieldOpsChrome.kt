package com.harid.fieldopslite.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme

/** Surface-blended Material 3 top app bar shared across FieldOps Lite destinations. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldOpsTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    centered: Boolean = false,
    trailingBadge: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surface,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val navIcon: @Composable () -> Unit = {
        if (onNavigateBack != null) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.defaultMinSize(
                    minWidth = FieldOpsDimens.MinTouchTarget,
                    minHeight = FieldOpsDimens.MinTouchTarget,
                ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.cd_navigate_back),
                )
            }
        }
    }
    val combinedActions: @Composable RowScope.() -> Unit = {
        if (trailingBadge != null) {
            trailingBadge()
        }
        actions()
    }

    if (centered) {
        CenterAlignedTopAppBar(
            title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
            modifier = modifier,
            navigationIcon = navIcon,
            actions = combinedActions,
            colors = colors,
        )
    } else {
        TopAppBar(
            title = { Text(text = title, style = MaterialTheme.typography.headlineSmall) },
            modifier = modifier,
            navigationIcon = navIcon,
            actions = combinedActions,
            colors = colors,
        )
    }
}

/** Shadowless tonal section card grouping related content on `surfaceContainerLowest`. */
@Composable
fun FieldOpsSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = FieldOpsDimens.SpacingXxs,
    ) {
        Column(content = content)
    }
}

@Preview(name = "Chrome Light", showBackground = true)
@Preview(name = "Chrome Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun FieldOpsChromePreview() {
    FieldOpsLiteTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(FieldOpsDimens.SpacingMd)) {
                FieldOpsTopAppBar(
                    title = "Dashboard",
                    trailingBadge = {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "Offline ready",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(
                                    horizontal = FieldOpsDimens.SpacingMd,
                                    vertical = FieldOpsDimens.SpacingXs,
                                ),
                            )
                        }
                    },
                )
                FieldOpsSectionCard(modifier = Modifier.padding(top = FieldOpsDimens.SpacingSm)) {
                    Text(
                        text = "Grouped tonal section card",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(FieldOpsDimens.SpacingLg),
                    )
                }
            }
        }
    }
}
