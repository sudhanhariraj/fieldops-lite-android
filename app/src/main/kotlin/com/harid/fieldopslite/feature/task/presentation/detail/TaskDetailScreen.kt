package com.harid.fieldopslite.feature.task.presentation.detail

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSectionCard
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSegmentedSelector
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsTheme
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent
import com.harid.fieldopslite.feature.task.presentation.components.OverdueBadge
import com.harid.fieldopslite.feature.task.presentation.components.TaskPriorityBadge
import com.harid.fieldopslite.feature.task.presentation.components.TaskStatusBadge
import com.harid.fieldopslite.feature.task.presentation.mapper.labelResId
import com.harid.fieldopslite.navigation.TaskDetailKey

/** Stateful Navigation 3 route for [TaskDetailScreen]. */
@Composable
fun TaskDetailRoute(
    navKey: TaskDetailKey,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToConflict: (String) -> Unit = {},
    viewModel: TaskDetailViewModel =
        hiltViewModel<TaskDetailViewModel, TaskDetailViewModel.Factory>(
            creationCallback = { factory -> factory.create(navKey) },
        ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, onNavigateBack, onNavigateToEdit, onNavigateToConflict) {
        viewModel.effects.collect { effect ->
            when (effect) {
                TaskDetailEffect.NavigateBack,
                TaskDetailEffect.DeletedAndNavigateBack,
                -> onNavigateBack()
                is TaskDetailEffect.NavigateToEdit -> onNavigateToEdit(effect.taskId)
                is TaskDetailEffect.NavigateToConflict -> onNavigateToConflict(effect.taskId)
            }
        }
    }

    TaskDetailScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

/**
 * Stateless Task Detail screen displaying grouped tonal metadata card, connected status switcher,
 * and accessible edit/delete controls (`US4`, `FR-004`).
 */
@Composable
fun TaskDetailScreen(
    uiState: TaskDetailUiState,
    onEvent: (TaskDetailUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(R.string.task_detail_title),
                onNavigateBack = { onEvent(TaskDetailUiEvent.NavigateBackClicked) },
                centered = true,
            )
        },
    ) { innerPadding ->
        when (uiState) {
            TaskDetailUiState.Loading -> LoadingStateContent(modifier = Modifier.padding(innerPadding))
            is TaskDetailUiState.NotFound -> CenteredStatusMessage(
                title = stringResource(R.string.task_detail_not_found_title),
                message = stringResource(uiState.messageResId),
                iconResId = R.drawable.ic_search,
                actionLabel = stringResource(R.string.cd_navigate_back),
                onAction = { onEvent(TaskDetailUiEvent.NavigateBackClicked) },
                modifier = Modifier.padding(innerPadding),
            )
            is TaskDetailUiState.Error -> CenteredStatusMessage(
                title = stringResource(R.string.task_detail_title),
                message = stringResource(uiState.messageResId),
                iconResId = R.drawable.ic_warning,
                actionLabel = stringResource(R.string.action_try_again),
                onAction = { onEvent(TaskDetailUiEvent.Retry) },
                modifier = Modifier.padding(innerPadding),
            )
            is TaskDetailUiState.Content -> {
                TaskDetailContent(
                    state = uiState,
                    onEvent = onEvent,
                    modifier = Modifier.padding(innerPadding),
                )
                if (uiState.showDeleteConfirmation) {
                    AlertDialog(
                        onDismissRequest = { onEvent(TaskDetailUiEvent.DismissDeleteConfirmation) },
                        shape = MaterialTheme.shapes.extraLarge,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        title = { Text(text = stringResource(R.string.task_detail_delete_title)) },
                        text = { Text(text = stringResource(R.string.task_detail_delete_message)) },
                        confirmButton = {
                            TextButton(
                                onClick = { onEvent(TaskDetailUiEvent.ConfirmDelete) },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Text(text = stringResource(R.string.action_delete))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { onEvent(TaskDetailUiEvent.DismissDeleteConfirmation) }) {
                                Text(text = stringResource(R.string.action_cancel))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskDetailContent(
    state: TaskDetailUiState.Content,
    onEvent: (TaskDetailUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val task = state.task
    val statusLabels = TaskStatus.entries.map { stringResource(it.labelResId()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(FieldOpsDimens.SpacingLg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FieldOpsDimens.MaxContentWidth),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
        ) {
            if (state.isConflicted) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = FieldOpsTheme.colors.overdueContainer,
                    contentColor = FieldOpsTheme.colors.onOverdueContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FieldOpsDimens.SpacingLg),
                        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                    ) {
                        Text(
                            text = stringResource(R.string.conflict_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.conflict_banner_message),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(
                            onClick = { onEvent(TaskDetailUiEvent.ResolveConflictClicked) },
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                        ) {
                            Text(text = stringResource(R.string.conflict_action_resolve_conflict))
                        }
                    }
                }
            }

            if (state.actionErrorResId != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = FieldOpsDimens.SpacingLg,
                                vertical = FieldOpsDimens.SpacingSm,
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(state.actionErrorResId),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onEvent(TaskDetailUiEvent.DismissActionError) },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Text(text = stringResource(R.string.action_dismiss))
                        }
                    }
                }
            }

            FieldOpsSectionCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingCardCompact),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
                    ) {
                        if (task.isOverdue) {
                            OverdueBadge()
                        }
                        TaskStatusBadge(status = task.status)
                        TaskPriorityBadge(priority = task.priority)
                    }
                    DetailLabeledSection(
                        label = stringResource(R.string.task_detail_description_label),
                        value = task.description.ifBlank { stringResource(R.string.task_detail_no_description) },
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FieldOpsDimens.SpacingLg),
                            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                        ) {
                            Text(
                                text = stringResource(R.string.task_detail_schedule_heading),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            DetailKeyValueRow(
                                label = stringResource(R.string.task_detail_priority_label),
                                value = stringResource(task.priority.labelResId()),
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DetailKeyValueRow(
                                label = stringResource(R.string.task_detail_due_date_label),
                                value = task.dueDateText ?: stringResource(R.string.task_no_due_date),
                                highlightError = task.isOverdue,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DetailKeyValueRow(
                                label = stringResource(R.string.task_detail_created_label),
                                value = task.createdAtText,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DetailKeyValueRow(
                                label = stringResource(R.string.task_detail_updated_label),
                                value = task.updatedAtText,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
                Text(
                    text = stringResource(R.string.task_detail_status_label),
                    style = MaterialTheme.typography.titleMedium,
                )
                FieldOpsSegmentedSelector(
                    options = TaskStatus.entries,
                    selectedOption = task.status,
                    onOptionSelected = { onEvent(TaskDetailUiEvent.ChangeStatus(it)) },
                    optionLabel = { status -> statusLabels[status.ordinal] },
                    enabled = !state.isConflicted && !state.isUpdatingStatus && !state.isDeleting,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            ) {
                Button(
                    onClick = { onEvent(TaskDetailUiEvent.EditClicked) },
                    enabled = !state.isConflicted && !state.isDeleting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = null,
                        modifier = Modifier.size(FieldOpsDimens.IconSm),
                    )
                    Spacer(modifier = Modifier.width(FieldOpsDimens.SpacingSm))
                    Text(text = stringResource(R.string.task_detail_edit))
                }
                OutlinedButton(
                    onClick = { onEvent(TaskDetailUiEvent.RequestDelete) },
                    enabled = !state.isDeleting,
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        modifier = Modifier.size(FieldOpsDimens.IconSm),
                    )
                    Spacer(modifier = Modifier.width(FieldOpsDimens.SpacingSm))
                    Text(text = stringResource(R.string.task_detail_delete))
                }
            }
        }
    }
}

@Composable
private fun DetailLabeledSection(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun DetailKeyValueRow(
    label: String,
    value: String,
    highlightError: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlightError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Preview(showBackground = true, name = "Detail Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Detail Content - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Detail Content - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "Detail Content - Expanded")
@Composable
private fun TaskDetailContentPreview() {
    FieldOpsLiteTheme {
        TaskDetailScreen(
            uiState = TaskDetailUiState.Content(
                task = TaskDetailUiModel(
                    id = "1",
                    title = "Inspect primary substation valve",
                    description = "Verify pressure gauges and record meter readings.",
                    status = TaskStatus.IN_PROGRESS,
                    priority = TaskPriority.HIGH,
                    dueDateText = "2026-12-16",
                    createdAtText = "2026-12-10 09:00",
                    updatedAtText = "2026-12-12 14:15",
                    isOverdue = true,
                ),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Detail Loading - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Detail Loading - Dark")
@Composable
private fun TaskDetailLoadingPreview() {
    FieldOpsLiteTheme {
        TaskDetailScreen(uiState = TaskDetailUiState.Loading, onEvent = {})
    }
}

@Preview(showBackground = true, name = "Detail NotFound - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Detail NotFound - Dark")
@Composable
private fun TaskDetailNotFoundPreview() {
    FieldOpsLiteTheme {
        TaskDetailScreen(
            uiState = TaskDetailUiState.NotFound(R.string.task_detail_not_found_message),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Detail Error - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Detail Error - Dark")
@Composable
private fun TaskDetailErrorPreview() {
    FieldOpsLiteTheme {
        TaskDetailScreen(
            uiState = TaskDetailUiState.Error(R.string.task_detail_error_message),
            onEvent = {},
        )
    }
}
