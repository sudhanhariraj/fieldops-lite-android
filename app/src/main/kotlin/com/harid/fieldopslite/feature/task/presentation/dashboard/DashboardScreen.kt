package com.harid.fieldopslite.feature.task.presentation.dashboard

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent
import com.harid.fieldopslite.feature.task.presentation.components.TaskSummaryCard
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel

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

    LaunchedEffect(viewModel, onNavigateToCreateTask, onNavigateToTaskList, onNavigateToTaskDetail) {
        viewModel.effects.collect { effect ->
            when (effect) {
                DashboardEffect.NavigateToCreateTask -> onNavigateToCreateTask()
                DashboardEffect.NavigateToTaskList -> onNavigateToTaskList()
                is DashboardEffect.NavigateToTaskDetail -> onNavigateToTaskDetail(effect.taskId)
            }
        }
    }

    DashboardScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

/** Stateless adaptive Dashboard screen (`US1`, `FR-001`, `FR-005`). */
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onEvent: (DashboardUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(R.string.dashboard_title),
                trailingBadge = {
                    Surface(
                        modifier = Modifier.padding(end = FieldOpsDimens.SpacingLg),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.badge_offline_ready),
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
                actionLabel = stringResource(R.string.dashboard_quick_create),
                onAction = { onEvent(DashboardUiEvent.CreateTaskClicked) },
                modifier = Modifier.padding(innerPadding),
            )
            is DashboardUiState.Error -> CenteredStatusMessage(
                title = stringResource(R.string.dashboard_title),
                message = stringResource(uiState.messageResId),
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
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isExpanded = maxWidth >= FieldOpsDimens.ExpandedWidthBreakpoint

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = FieldOpsDimens.MaxContentWidth),
            contentPadding = PaddingValues(
                start = FieldOpsDimens.SpacingLg,
                end = FieldOpsDimens.SpacingLg,
                top = innerPadding.calculateTopPadding() + FieldOpsDimens.SpacingLg,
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
                    OutlinedButton(
                        onClick = { onEvent(DashboardUiEvent.ViewAllTasksClicked) },
                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.dashboard_view_all_tasks))
                    }
                }
            }

            if (summary.upcomingTasks.isEmpty()) {
                item(key = "no_upcoming", contentType = "empty_upcoming") {
                    Text(
                        text = stringResource(R.string.dashboard_no_upcoming_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkloadSummaryGrid(
    summary: DashboardSummaryUiModel,
    isExpanded: Boolean,
) {
    val metrics = listOf(
        stringResource(R.string.dashboard_total_tasks) to summary.totalCount,
        stringResource(R.string.status_todo) to summary.todoCount,
        stringResource(R.string.status_in_progress) to summary.inProgressCount,
        stringResource(R.string.status_completed) to summary.completedCount,
    )
    val columns = if (isExpanded) 4 else 2

    Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd)) {
        metrics.chunked(columns).forEach { rowMetrics ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            ) {
                rowMetrics.forEach { (label, count) ->
                    WorkloadMetricCard(
                        label = label,
                        count = count,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkloadMetricCard(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
