package com.harid.fieldopslite.feature.task.presentation.dashboard

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsTheme
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent
import com.harid.fieldopslite.feature.task.presentation.components.TaskSummaryCard
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel
import com.harid.fieldopslite.feature.task.presentation.mapper.nextQuickStatus

/** Stateful Navigation 3 route connecting [DashboardViewModel] to [DashboardScreen]. */
@Composable
fun DashboardRoute(
    onNavigateToCreateTask: () -> Unit,
    onNavigateToTaskList: () -> Unit,
    onNavigateToTaskDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncBadge by viewModel.syncBadge.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(
        viewModel,
        onNavigateToCreateTask,
        onNavigateToTaskList,
        onNavigateToTaskDetail,
        resources,
    ) {
        viewModel.effects.collect { effect ->
            when (effect) {
                DashboardEffect.NavigateToCreateTask -> onNavigateToCreateTask()
                DashboardEffect.NavigateToTaskList -> onNavigateToTaskList()
                is DashboardEffect.NavigateToTaskDetail -> onNavigateToTaskDetail(effect.taskId)
                is DashboardEffect.ShowMessage ->
                    snackbarHostState.showSnackbar(resources.getString(effect.messageResId))
            }
        }
    }

    DashboardScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        syncBadge = syncBadge,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

/** Stateless adaptive Dashboard screen (`US1`, `FR-001`, `FR-002`). */
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onEvent: (DashboardUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    syncBadge: DashboardSyncBadgeUi = DashboardSyncBadgeUi.OfflineReady,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(R.string.dashboard_title),
                trailingBadge = {
                    val (badgeText, containerColor, contentColor) = when (syncBadge) {
                        DashboardSyncBadgeUi.OfflineReady -> Triple(
                            stringResource(R.string.badge_offline_ready),
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )

                        DashboardSyncBadgeUi.Synced -> Triple(
                            stringResource(R.string.sync_status_synced_badge),
                            FieldOpsTheme.colors.completedContainer,
                            FieldOpsTheme.colors.onCompletedContainer,
                        )

                        is DashboardSyncBadgeUi.Pending -> Triple(
                            pluralStringResource(R.plurals.dashboard_badge_pending, syncBadge.count, syncBadge.count),
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )

                        DashboardSyncBadgeUi.Syncing -> Triple(
                            stringResource(R.string.sync_status_syncing_badge),
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )

                        DashboardSyncBadgeUi.Failed -> Triple(
                            stringResource(R.string.sync_status_failed_badge),
                            MaterialTheme.colorScheme.errorContainer,
                            MaterialTheme.colorScheme.onErrorContainer,
                        )

                        is DashboardSyncBadgeUi.Conflicted -> Triple(
                            pluralStringResource(
                                R.plurals.dashboard_badge_conflicted,
                                syncBadge.count,
                                syncBadge.count,
                            ),
                            FieldOpsTheme.colors.overdueContainer,
                            FieldOpsTheme.colors.onOverdueContainer,
                        )
                    }
                    Surface(
                        modifier = Modifier.padding(end = FieldOpsDimens.SpacingLg),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = containerColor,
                        contentColor = contentColor,
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(
                                horizontal = FieldOpsDimens.SpacingMd,
                                vertical = FieldOpsDimens.SpacingXs,
                            ),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (uiState is DashboardUiState.Content) {
                val createLabel = stringResource(R.string.dashboard_quick_create)
                ExtendedFloatingActionButton(
                    onClick = { onEvent(DashboardUiEvent.CreateTaskClicked) },
                    shape = MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.semantics { contentDescription = createLabel },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                        )
                    },
                    text = { Text(text = createLabel) },
                )
            }
        },
    ) { innerPadding ->
        when (uiState) {
            DashboardUiState.Loading -> LoadingStateContent(modifier = Modifier.padding(innerPadding))
            DashboardUiState.Empty -> CenteredStatusMessage(
                title = stringResource(R.string.dashboard_empty_title),
                message = stringResource(R.string.dashboard_empty_message),
                iconResId = R.drawable.ic_dashboard,
                actionLabel = stringResource(R.string.dashboard_quick_create),
                onAction = { onEvent(DashboardUiEvent.CreateTaskClicked) },
                modifier = Modifier.padding(innerPadding),
            )
            is DashboardUiState.Error -> CenteredStatusMessage(
                title = stringResource(R.string.dashboard_title),
                message = stringResource(uiState.messageResId),
                iconResId = R.drawable.ic_warning,
                actionLabel = stringResource(R.string.action_try_again),
                onAction = { onEvent(DashboardUiEvent.Retry) },
                modifier = Modifier.padding(innerPadding),
            )
            is DashboardUiState.Content -> DashboardContent(
                summary = uiState.summary,
                innerPadding = innerPadding,
                onEvent = onEvent,
            )
        }
    }
}

@Composable
private fun DashboardContent(
    summary: DashboardSummaryUiModel,
    innerPadding: PaddingValues,
    onEvent: (DashboardUiEvent) -> Unit,
) {
    val listState = rememberLazyListState()

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isExpanded = maxWidth >= FieldOpsDimens.ExpandedWidthBreakpoint

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = FieldOpsDimens.MaxContentWidth),
            contentPadding = PaddingValues(
                start = FieldOpsDimens.SpacingLg,
                end = FieldOpsDimens.SpacingLg,
                top = innerPadding.calculateTopPadding() + FieldOpsDimens.SpacingMd,
                bottom = innerPadding.calculateBottomPadding() + FieldOpsDimens.FabBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
        ) {
            item(key = "overview_heading", contentType = "heading") {
                Text(
                    text = stringResource(R.string.dashboard_overview_heading),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            item(key = "overview_grid", contentType = "overview_grid") {
                WorkloadSummaryGrid(
                    summary = summary,
                    isExpanded = isExpanded,
                )
            }

            if (summary.overdueCount > 0) {
                item(key = "overdue_strip", contentType = "overdue_strip") {
                    OverdueHighlightStrip(
                        overdueCount = summary.overdueCount,
                        onClick = { onEvent(DashboardUiEvent.ViewAllTasksClicked) },
                    )
                }
            }

            item(key = "upcoming_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_upcoming_heading),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onEvent(DashboardUiEvent.ViewAllTasksClicked) },
                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.dashboard_view_all_tasks))
                    }
                }
            }

            if (summary.upcomingTasks.isEmpty()) {
                item(key = "no_upcoming", contentType = "empty_upcoming") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_no_upcoming_message),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(FieldOpsDimens.SpacingLg),
                        )
                    }
                }
            } else {
                items(
                    items = summary.upcomingTasks,
                    key = { it.id },
                    contentType = { "upcoming_task" },
                ) { task ->
                    TaskSummaryCard(
                        task = task,
                        onClick = { onEvent(DashboardUiEvent.OpenTaskClicked(task.id)) },
                        onStatusToggle = {
                            onEvent(
                                DashboardUiEvent.ChangeTaskStatus(
                                    taskId = task.id,
                                    newStatus = task.status.nextQuickStatus(),
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Immutable
private data class KpiMetricUi(
    val label: String,
    val count: Int,
    @param:DrawableRes val iconResId: Int,
    val badgeContainerColor: Color,
    val badgeContentColor: Color,
    val countColor: Color,
)

@Composable
private fun WorkloadSummaryGrid(
    summary: DashboardSummaryUiModel,
    isExpanded: Boolean,
) {
    val extended = FieldOpsTheme.colors
    val metrics = listOf(
        KpiMetricUi(
            label = stringResource(R.string.dashboard_total_tasks),
            count = summary.totalCount,
            iconResId = R.drawable.ic_dashboard,
            badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
            badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            countColor = MaterialTheme.colorScheme.primary,
        ),
        KpiMetricUi(
            label = stringResource(R.string.status_todo),
            count = summary.todoCount,
            iconResId = R.drawable.ic_tasks,
            badgeContainerColor = extended.todoContainer,
            badgeContentColor = extended.onTodoContainer,
            countColor = MaterialTheme.colorScheme.onSurface,
        ),
        KpiMetricUi(
            label = stringResource(R.string.status_in_progress),
            count = summary.inProgressCount,
            iconResId = R.drawable.ic_play_arrow,
            badgeContainerColor = extended.inProgressContainer,
            badgeContentColor = extended.onInProgressContainer,
            countColor = extended.onInProgressContainer,
        ),
        KpiMetricUi(
            label = stringResource(R.string.status_completed),
            count = summary.completedCount,
            iconResId = R.drawable.ic_check,
            badgeContainerColor = extended.completedContainer,
            badgeContentColor = extended.onCompletedContainer,
            countColor = extended.onCompletedContainer,
        ),
    )
    val columns = if (isExpanded) 4 else 2

    Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd)) {
        metrics.chunked(columns).forEach { rowMetrics ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            ) {
                rowMetrics.forEach { metric ->
                    WorkloadMetricCard(
                        metric = metric,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkloadMetricCard(
    metric: KpiMetricUi,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = metric.count.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = metric.countColor,
                    maxLines = 1,
                )
                Surface(
                    modifier = Modifier.size(FieldOpsDimens.KpiIconBadgeSize),
                    shape = CircleShape,
                    color = metric.badgeContainerColor,
                    contentColor = metric.badgeContentColor,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(metric.iconResId),
                            contentDescription = null,
                            modifier = Modifier.size(FieldOpsDimens.IconSm),
                        )
                    }
                }
            }
            Text(
                text = metric.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OverdueHighlightStrip(
    overdueCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = FieldOpsTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
        shape = MaterialTheme.shapes.large,
        color = extended.overdueContainer,
        contentColor = extended.onOverdueContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = FieldOpsDimens.SpacingLg,
                    vertical = FieldOpsDimens.SpacingMd,
                ),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_schedule),
                contentDescription = null,
                modifier = Modifier.size(FieldOpsDimens.IconMd),
            )
            Text(
                text = pluralStringResource(
                    id = R.plurals.dashboard_overdue_attention,
                    count = overdueCount,
                    overdueCount,
                ),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.dashboard_overdue_action),
                style = MaterialTheme.typography.labelLarge,
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(FieldOpsDimens.IconSm),
            )
        }
    }
}

@Preview(showBackground = true, name = "Dashboard Loading - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dashboard Loading - Dark")
@Composable
private fun DashboardLoadingPreview() {
    FieldOpsLiteTheme {
        DashboardScreen(uiState = DashboardUiState.Loading, onEvent = {})
    }
}

@Preview(showBackground = true, name = "Dashboard Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dashboard Content - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Dashboard Content - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "Dashboard Content - Expanded")
@Composable
private fun DashboardContentPreview() {
    FieldOpsLiteTheme {
        DashboardScreen(
            uiState = DashboardUiState.Content(
                summary = DashboardSummaryUiModel(
                    totalCount = 7,
                    todoCount = 3,
                    inProgressCount = 2,
                    completedCount = 2,
                    overdueCount = 1,
                    upcomingTasks = listOf(
                        TaskListItemUiModel(
                            id = "1",
                            title = "Inspect generator meter",
                            description = "Check primary substation readings",
                            priority = TaskPriority.HIGH,
                            status = TaskStatus.TODO,
                            dueDateText = "2026-12-16",
                            isOverdue = true,
                        ),
                        TaskListItemUiModel(
                            id = "2",
                            title = "Replace coolant filter",
                            description = "",
                            priority = TaskPriority.MEDIUM,
                            status = TaskStatus.IN_PROGRESS,
                            dueDateText = "2026-12-20",
                            isOverdue = false,
                        ),
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Dashboard Empty - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dashboard Empty - Dark")
@Composable
private fun DashboardEmptyPreview() {
    FieldOpsLiteTheme {
        DashboardScreen(uiState = DashboardUiState.Empty, onEvent = {})
    }
}

@Preview(showBackground = true, name = "Dashboard Error - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dashboard Error - Dark")
@Composable
private fun DashboardErrorPreview() {
    FieldOpsLiteTheme {
        DashboardScreen(
            uiState = DashboardUiState.Error(R.string.dashboard_error_message),
            onEvent = {},
        )
    }
}
