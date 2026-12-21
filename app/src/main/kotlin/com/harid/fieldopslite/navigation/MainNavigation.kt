package com.harid.fieldopslite.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavKeySerializer
import androidx.navigation3.ui.NavDisplay
import com.harid.fieldopslite.feature.auth.presentation.AccountRoute
import com.harid.fieldopslite.feature.home.presentation.UnavailableDestinationScreen
import com.harid.fieldopslite.feature.settings.presentation.SettingsRoute
import com.harid.fieldopslite.feature.sync.presentation.SyncStatusRoute
import com.harid.fieldopslite.feature.sync.presentation.conflict.ConflictResolutionRoute
import com.harid.fieldopslite.feature.task.presentation.dashboard.DashboardRoute
import com.harid.fieldopslite.feature.task.presentation.detail.TaskDetailRoute
import com.harid.fieldopslite.feature.task.presentation.form.TaskFormRoute
import com.harid.fieldopslite.feature.task.presentation.list.TaskListRoute

/** Root Navigation 3 host managing adaptive top-level tabs, secondary task flows, and unknown-key fallback. */
@Composable
fun MainNavigation(
    modifier: Modifier = Modifier,
    initialTopLevelRoute: NavKey = DashboardKey,
    backStacks: Map<NavKey, NavBackStack<NavKey>>? = null,
    dashboardContent: @Composable (
        onNavigateToCreateTask: () -> Unit,
        onNavigateToTaskList: () -> Unit,
        onNavigateToTaskDetail: (String) -> Unit,
    ) -> Unit = { onCreateTask, onViewAllTasks, onOpenTask ->
        DashboardRoute(
            onNavigateToCreateTask = onCreateTask,
            onNavigateToTaskList = onViewAllTasks,
            onNavigateToTaskDetail = onOpenTask,
        )
    },
) {
    val defaultDashboardStack = rememberNavBackStack(DashboardKey)
    val defaultTaskListStack = rememberNavBackStack(TaskListKey)
    val defaultSettingsStack = rememberNavBackStack(SettingsKey)
    val resolvedBackStacks = remember(backStacks) {
        backStacks ?: mapOf(
            DashboardKey to defaultDashboardStack,
            TaskListKey to defaultTaskListStack,
            SettingsKey to defaultSettingsStack,
        )
    }

    val topLevelRoutes = remember {
        setOf<NavKey>(DashboardKey, TaskListKey, SettingsKey)
    }
    var currentTopLevelRoute by rememberSerializable(stateSerializer = NavKeySerializer()) {
        mutableStateOf(initialTopLevelRoute)
    }

    val navigator = remember(resolvedBackStacks) {
        AppNavigator(
            startRoute = DashboardKey,
            topLevelRoutes = topLevelRoutes,
            getTopLevelRoute = { currentTopLevelRoute },
            setTopLevelRoute = { currentTopLevelRoute = it },
            backStacks = resolvedBackStacks,
        )
    }

    val resolvedEntryProvider = entryProvider<NavKey>(
        fallback = { unknownKey ->
            NavEntry(unknownKey) {
                var retryAttempt by remember(unknownKey) { mutableIntStateOf(0) }
                UnavailableDestinationScreen(
                    onNavigateBack = { navigator.navigateBack() },
                    onRetry = {
                        retryAttempt++
                        navigator.navigateTo(unknownKey)
                    },
                    onReturnToHome = { navigator.returnToDashboard() },
                )
            }
        },
    ) {
        entry<DashboardKey> {
            dashboardContent(
                { navigator.navigateTo(TaskFormKey()) },
                { navigator.navigateTo(TaskListKey) },
                { taskId -> navigator.navigateTo(TaskDetailKey(taskId)) },
            )
        }
        entry<TaskListKey> {
            TaskListRoute(
                onNavigateToTaskDetail = { taskId -> navigator.navigateTo(TaskDetailKey(taskId)) },
                onNavigateToCreateTask = { navigator.navigateTo(TaskFormKey()) },
            )
        }
        entry<SettingsKey> {
            SettingsRoute(
                onNavigateToAccount = { navigator.navigateTo(AccountKey) },
                onNavigateToSyncStatus = { navigator.navigateTo(SyncStatusKey) },
            )
        }
        entry<TaskDetailKey> { key ->
            TaskDetailRoute(
                navKey = key,
                onNavigateBack = { navigator.navigateBack() },
                onNavigateToEdit = { taskId -> navigator.navigateTo(TaskFormKey(taskId)) },
                onNavigateToConflict = { taskId -> navigator.navigateTo(ConflictResolutionKey(taskId)) },
            )
        }
        entry<TaskFormKey> { key ->
            TaskFormRoute(
                navKey = key,
                onNavigateBack = { navigator.navigateBack() },
            )
        }
        entry<AccountKey> {
            AccountRoute(
                onNavigateBack = { navigator.navigateBack() },
            )
        }
        entry<SyncStatusKey> {
            SyncStatusRoute(
                onNavigateBack = { navigator.navigateBack() },
                onNavigateToConflict = { taskId -> navigator.navigateTo(ConflictResolutionKey(taskId)) },
            )
        }
        entry<ConflictResolutionKey> { key ->
            ConflictResolutionRoute(
                navKey = key,
                onNavigateBack = { navigator.navigateBack() },
            )
        }
    }

    val decoratedEntriesByTab = resolvedBackStacks.mapValues { (_, stack) ->
        rememberDecoratedNavEntries(
            backStack = stack,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = resolvedEntryProvider,
        )
    }

    val activeEntries = navigator.activeTopLevelKeys()
        .flatMap { tabKey -> decoratedEntriesByTab[tabKey].orEmpty() }

    TopLevelNavigationShell(
        selectedRoute = navigator.currentTopLevelRoute,
        showTopLevelNavigation = navigator.isTopLevelDestinationActive,
        onSelectDestination = { destination -> navigator.navigateTo(destination) },
        modifier = modifier,
    ) {
        NavDisplay(
            entries = activeEntries,
            onBack = { navigator.navigateBack() },
        )
    }
}
