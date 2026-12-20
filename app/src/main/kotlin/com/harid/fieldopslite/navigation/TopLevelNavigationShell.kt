package com.harid.fieldopslite.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavKey
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens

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
 * Adaptive navigation container showing [NavigationBar] on compact widths (`< 600.dp`) and
 * [NavigationRail] on expanded widths (`>= 600.dp`) when a top-level route is active.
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
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = destination.routeKey == selectedRoute
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectDestination(destination.routeKey) },
                                icon = {
                                    Icon(
                                        painter = painterResource(destination.iconResId),
                                        contentDescription = stringResource(destination.labelResId),
                                    )
                                },
                                label = { Text(text = stringResource(destination.labelResId)) },
                            )
                        }
                    }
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
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showTopLevelNavigation) {
                        NavigationBar {
                            TopLevelDestination.entries.forEach { destination ->
                                val selected = destination.routeKey == selectedRoute
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onSelectDestination(destination.routeKey) },
                                    icon = {
                                        Icon(
                                            painter = painterResource(destination.iconResId),
                                            contentDescription = stringResource(destination.labelResId),
                                        )
                                    },
                                    label = { Text(text = stringResource(destination.labelResId)) },
                                )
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
