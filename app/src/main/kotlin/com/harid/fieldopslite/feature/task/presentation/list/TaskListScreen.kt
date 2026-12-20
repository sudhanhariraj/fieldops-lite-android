package com.harid.fieldopslite.feature.task.presentation.list

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.task.domain.model.SortDirection
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskSortOption
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent
import com.harid.fieldopslite.feature.task.presentation.components.TaskSummaryCard
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel
import com.harid.fieldopslite.feature.task.presentation.mapper.labelResId

/** Stateful Navigation 3 route for [TaskListScreen]. */
@Composable
fun TaskListRoute(
    onNavigateToTaskDetail: (String) -> Unit,
    onNavigateToCreateTask: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel, onNavigateToTaskDetail, onNavigateToCreateTask, resources) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TaskListEffect.NavigateToTaskDetail -> onNavigateToTaskDetail(effect.taskId)
                TaskListEffect.NavigateToCreateTask -> onNavigateToCreateTask()
                is TaskListEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.messageResId))
            }
        }
    }

    TaskListScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

/** Stateless adaptive Task List screen supporting search, filters, sorting, and empty/no-results/error states. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    uiState: TaskListUiState,
    onEvent: (TaskListUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(text = stringResource(R.string.task_list_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
        floatingActionButton = {
            val createLabel = stringResource(R.string.dashboard_quick_create)
            ExtendedFloatingActionButton(
                onClick = { onEvent(TaskListUiEvent.CreateTaskClicked) },
                modifier = Modifier.semantics { contentDescription = createLabel },
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                    )
                },
                text = { Text(text = createLabel) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = FieldOpsDimens.MaxContentWidth),
            ) {
                TaskListControls(
                    criteria = uiState.criteria,
                    onEvent = onEvent,
                )

                when {
                    uiState.isLoading -> LoadingStateContent(modifier = Modifier.weight(1f))
                    uiState.errorMessageResId != null -> CenteredStatusMessage(
                        title = stringResource(R.string.task_list_title),
                        message = stringResource(uiState.errorMessageResId),
                        actionLabel = stringResource(R.string.action_try_again),
                        onAction = { onEvent(TaskListUiEvent.Retry) },
                        modifier = Modifier.weight(1f),
                    )
                    uiState.tasks.isEmpty() && uiState.hasAnyFilterOrSearch -> CenteredStatusMessage(
                        title = stringResource(R.string.task_list_no_results_title),
                        message = stringResource(R.string.task_list_no_results_message),
                        actionLabel = stringResource(R.string.task_list_clear_criteria),
                        onAction = { onEvent(TaskListUiEvent.ClearCriteria) },
                        modifier = Modifier.weight(1f),
                    )
                    uiState.tasks.isEmpty() -> CenteredStatusMessage(
                        title = stringResource(R.string.task_list_empty_title),
                        message = stringResource(R.string.task_list_empty_message),
                        actionLabel = stringResource(R.string.dashboard_quick_create),
                        onAction = { onEvent(TaskListUiEvent.CreateTaskClicked) },
                        modifier = Modifier.weight(1f),
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = FieldOpsDimens.TaskGridMinCellWidth),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = FieldOpsDimens.SpacingLg,
                            end = FieldOpsDimens.SpacingLg,
                            top = FieldOpsDimens.SpacingSm,
                            bottom = FieldOpsDimens.FabBottomPadding,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                    ) {
                        items(
                            items = uiState.tasks,
                            key = { it.id },
                            contentType = { "task_summary" },
                        ) { task ->
                            TaskSummaryCard(
                                task = task,
                                onClick = { onEvent(TaskListUiEvent.OpenTaskClicked(task.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskListControls(
    criteria: TaskQuery,
    onEvent: (TaskListUiEvent) -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = FieldOpsDimens.SpacingLg,
                vertical = FieldOpsDimens.SpacingSm,
            ),
        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
    ) {
        OutlinedTextField(
            value = criteria.searchQuery,
            onValueChange = { onEvent(TaskListUiEvent.SearchQueryChanged(it)) },
            placeholder = { Text(text = stringResource(R.string.task_list_search_placeholder)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = stringResource(R.string.task_list_search_label),
                )
            },
            trailingIcon = {
                if (criteria.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onEvent(TaskListUiEvent.SearchQueryChanged("")) },
                        modifier = Modifier.defaultMinSize(
                            minWidth = FieldOpsDimens.MinTouchTarget,
                            minHeight = FieldOpsDimens.MinTouchTarget,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.task_list_clear_search),
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TaskStatus.entries.forEach { status ->
                FilterChip(
                    selected = status in criteria.statuses,
                    onClick = { onEvent(TaskListUiEvent.ToggleStatusFilter(status)) },
                    label = { Text(text = stringResource(status.labelResId())) },
                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                )
            }
            TaskPriority.entries.forEach { priority ->
                FilterChip(
                    selected = priority in criteria.priorities,
                    onClick = { onEvent(TaskListUiEvent.TogglePriorityFilter(priority)) },
                    label = { Text(text = stringResource(priority.labelResId())) },
                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                OutlinedButton(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sort),
                        contentDescription = null,
                        modifier = Modifier.size(FieldOpsDimens.IconSm),
                    )
                    Spacer(modifier = Modifier.width(FieldOpsDimens.SpacingSm))
                    Text(
                        text = stringResource(
                            sortOptionLabelResId(criteria.sortBy, criteria.effectiveDirection),
                        ),
                    )
                }

                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                ) {
                    SORT_OPTIONS.forEach { (option, direction, labelResId) ->
                        DropdownMenuItem(
                            text = { Text(text = stringResource(labelResId)) },
                            onClick = {
                                sortMenuExpanded = false
                                onEvent(TaskListUiEvent.SelectSort(option, direction))
                            },
                        )
                    }
                }
            }
        }
    }
}

@StringRes
private fun sortOptionLabelResId(
    sortBy: TaskSortOption,
    direction: SortDirection,
): Int = when (sortBy to direction) {
    TaskSortOption.CREATED_AT to SortDirection.DESCENDING -> R.string.sort_created_newest
    TaskSortOption.CREATED_AT to SortDirection.ASCENDING -> R.string.sort_created_oldest
    TaskSortOption.DUE_DATE to SortDirection.ASCENDING -> R.string.sort_due_earliest
    TaskSortOption.DUE_DATE to SortDirection.DESCENDING -> R.string.sort_due_latest
    TaskSortOption.PRIORITY to SortDirection.DESCENDING -> R.string.sort_priority_high
    TaskSortOption.PRIORITY to SortDirection.ASCENDING -> R.string.sort_priority_low
    else -> R.string.sort_created_newest
}

private val SORT_OPTIONS: List<Triple<TaskSortOption, SortDirection, Int>> = listOf(
    Triple(TaskSortOption.CREATED_AT, SortDirection.DESCENDING, R.string.sort_created_newest),
    Triple(TaskSortOption.CREATED_AT, SortDirection.ASCENDING, R.string.sort_created_oldest),
    Triple(TaskSortOption.DUE_DATE, SortDirection.ASCENDING, R.string.sort_due_earliest),
    Triple(TaskSortOption.DUE_DATE, SortDirection.DESCENDING, R.string.sort_due_latest),
    Triple(TaskSortOption.PRIORITY, SortDirection.DESCENDING, R.string.sort_priority_high),
    Triple(TaskSortOption.PRIORITY, SortDirection.ASCENDING, R.string.sort_priority_low),
)

@Preview(showBackground = true, name = "TaskList Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "TaskList Content - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "TaskList Content - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "TaskList Content - Expanded")
@Composable
private fun TaskListContentPreview() {
    FieldOpsLiteTheme {
        TaskListScreen(
            uiState = TaskListUiState(
                isLoading = false,
                tasks = listOf(
                    TaskListItemUiModel(
                        id = "1",
                        title = "Inspect generator",
                        description = "Substation A",
                        priority = TaskPriority.HIGH,
                        status = TaskStatus.TODO,
                        dueDateText = "2026-12-16",
                        isOverdue = true,
                    ),
                    TaskListItemUiModel(
                        id = "2",
                        title = "Replace oil seal",
                        description = "Compressor unit 3",
                        priority = TaskPriority.MEDIUM,
                        status = TaskStatus.IN_PROGRESS,
                        dueDateText = "2026-12-22",
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "TaskList Empty - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "TaskList Empty - Dark")
@Composable
private fun TaskListEmptyPreview() {
    FieldOpsLiteTheme {
        TaskListScreen(
            uiState = TaskListUiState(isLoading = false, tasks = emptyList()),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "TaskList No Results - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "TaskList No Results - Dark")
@Composable
private fun TaskListNoResultsPreview() {
    FieldOpsLiteTheme {
        TaskListScreen(
            uiState = TaskListUiState(
                isLoading = false,
                criteria = TaskQuery(searchQuery = "turbine"),
                tasks = emptyList(),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "TaskList Error - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "TaskList Error - Dark")
@Composable
private fun TaskListErrorPreview() {
    FieldOpsLiteTheme {
        TaskListScreen(
            uiState = TaskListUiState(
                isLoading = false,
                errorMessageResId = R.string.task_list_error_message,
            ),
            onEvent = {},
        )
    }
}
