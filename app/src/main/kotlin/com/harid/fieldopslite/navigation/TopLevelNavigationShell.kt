package com.harid.fieldopslite.navigation

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme

/** Top-level destination metadata rendered in [NavigationBar] and [NavigationRail]. */
enum class TopLevelDestination(
    val routeKey: NavKey,
    @param:StringRes val labelResId: Int,
    @param:DrawableRes val iconResId: Int,
) {
    DASHBOARD(
        routeKey = DashboardKey,
        labelResId = R.string.nav_dashboard,
        iconResId = R.drawable.ic_dashboard,
    ),
    TASKS(
        routeKey = TaskListKey,
        labelResId = R.string.nav_tasks,
        iconResId = R.drawable.ic_tasks,
    ),
    SETTINGS(
        routeKey = SettingsKey,
        labelResId = R.string.nav_settings,
        iconResId = R.drawable.ic_settings,
    ),
}

/**
 * Adaptive navigation container showing a tonal [NavigationBar] on compact widths (`< 600.dp`) and
 * a tonal [NavigationRail] on expanded widths (`>= 600.dp`) when a top-level route is active.
 */
@Composable
fun TopLevelNavigationShell(
    selectedRoute: NavKey,
    showTopLevelNavigation: Boolean,
    onSelectDestination: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= FieldOpsDimens.ExpandedWidthBreakpoint

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (showTopLevelNavigation) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        val railItemColors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = destination.routeKey == selectedRoute
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectDestination(destination.routeKey) },
                                colors = railItemColors,
                                icon = {
                                    Icon(
                                        painter = painterResource(destination.iconResId),
                                        contentDescription = stringResource(destination.labelResId),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelResId),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    )
                                },
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                ) {
                    content()
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showTopLevelNavigation) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                tonalElevation = 0.dp,
                            ) {
                                val barItemColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TopLevelDestination.entries.forEach { destination ->
                                    val selected = destination.routeKey == selectedRoute
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { onSelectDestination(destination.routeKey) },
                                        colors = barItemColors,
                                        icon = {
                                            Icon(
                                                painter = painterResource(destination.iconResId),
                                                contentDescription = stringResource(destination.labelResId),
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(destination.labelResId),
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    content()
                }
            }
        }
    }
}

@Preview(name = "Nav Shell Compact Light", showBackground = true, widthDp = 390, heightDp = 760)
@Preview(
    name = "Nav Shell Compact Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
    widthDp = 390,
    heightDp = 760,
)
@Preview(name = "Nav Shell Expanded Light", showBackground = true, widthDp = 840, heightDp = 520)
@Composable
private fun TopLevelNavigationShellPreview() {
    FieldOpsLiteTheme {
        TopLevelNavigationShell(
            selectedRoute = DashboardKey,
            showTopLevelNavigation = true,
            onSelectDestination = {},
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(FieldOpsDimens.SpacingLg)) {
                Text(
                    text = "Dashboard Canvas",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        }
    }
}
