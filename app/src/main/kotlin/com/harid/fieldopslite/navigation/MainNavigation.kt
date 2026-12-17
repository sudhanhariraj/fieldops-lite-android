package com.harid.fieldopslite.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.harid.fieldopslite.feature.home.domain.FoundationDestination
import com.harid.fieldopslite.feature.home.presentation.AccountPlaceholderRoute
import com.harid.fieldopslite.feature.home.presentation.HomeRoute
import com.harid.fieldopslite.feature.home.presentation.SyncStatusPlaceholderRoute
import com.harid.fieldopslite.feature.home.presentation.TasksPlaceholderRoute
import com.harid.fieldopslite.feature.home.presentation.UnavailableDestinationScreen

/** Root Navigation 3 host owning the application back stack and destination fallback. */
@Composable
fun MainNavigation(
    modifier: Modifier = Modifier,
    backStack: MutableList<NavKey> = rememberNavBackStack(HomeKey),
    homeContent: @Composable (onNavigateTo: (FoundationDestination) -> Unit) -> Unit = { onNavigateTo ->
        HomeRoute(onNavigateToDestination = onNavigateTo)
    },
) {
    val navigator = remember(backStack) { AppNavigator(backStack) }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { navigator.navigateBack() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider(
            fallback = { unknownKey ->
                NavEntry(unknownKey) {
                    var retryAttempt by remember(unknownKey) { mutableIntStateOf(0) }
                    UnavailableDestinationScreen(
                        onNavigateBack = { navigator.navigateBack() },
                        onRetry = {
                            retryAttempt++
                            navigator.navigateTo(unknownKey)
                        },
                        onReturnToHome = { navigator.returnToHome() },
                    )
                }
            },
        ) {
            entry<HomeKey> {
                homeContent { destination ->
                    navigator.navigateTo(destination.toNavKey())
                }
            }
            entry<TasksPlaceholderKey> {
                TasksPlaceholderRoute(
                    onNavigateBack = { navigator.navigateBack() },
                    onReturnToHome = { navigator.returnToHome() },
                )
            }
            entry<AccountPlaceholderKey> {
                AccountPlaceholderRoute(
                    onNavigateBack = { navigator.navigateBack() },
                    onReturnToHome = { navigator.returnToHome() },
                )
            }
            entry<SyncStatusPlaceholderKey> {
                SyncStatusPlaceholderRoute(
                    onNavigateBack = { navigator.navigateBack() },
                    onReturnToHome = { navigator.returnToHome() },
                )
            }
        },
    )
}

private fun FoundationDestination.toNavKey(): NavKey = when (this) {
    FoundationDestination.TASKS -> TasksPlaceholderKey
    FoundationDestination.ACCOUNT -> AccountPlaceholderKey
    FoundationDestination.SYNC_STATUS -> SyncStatusPlaceholderKey
}
