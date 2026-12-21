package com.harid.fieldopslite.feature.sync.presentation.conflict

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSectionCard
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSegmentedSelector
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsTheme
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent
import com.harid.fieldopslite.feature.task.presentation.mapper.formatCalendarDate
import com.harid.fieldopslite.feature.task.presentation.mapper.labelResId
import com.harid.fieldopslite.navigation.ConflictResolutionKey
import java.time.Instant
import java.time.ZoneOffset

/** Stateful Navigation 3 route connecting [ConflictResolutionViewModel] to [ConflictResolutionScreen]. */
@Composable
fun ConflictResolutionRoute(
    navKey: ConflictResolutionKey,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConflictResolutionViewModel =
        hiltViewModel<ConflictResolutionViewModel, ConflictResolutionViewModel.Factory>(
            creationCallback = { factory -> factory.create(navKey) },
        ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel, onNavigateBack, resources) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ConflictResolutionEffect.NavigateBack -> onNavigateBack()
                is ConflictResolutionEffect.ResolvedAndNavigateBack -> onNavigateBack()
            }
        }
    }

    ConflictResolutionScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

/**
 * Stateless Conflict Resolution screen built on Cobalt-Blue Material 3 tokens (`FR-001`–`FR-010`).
 * Compares all five editable task fields + deletion state and executes offline-first choices.
 */
@Composable
fun ConflictResolutionScreen(
    uiState: ConflictResolutionUiState,
    onEvent: (ConflictResolutionUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(R.string.conflict_screen_title),
                onNavigateBack = { onEvent(ConflictResolutionUiEvent.NavigateBackClicked) },
            )
        },
    ) { innerPadding ->
        when (uiState) {
            ConflictResolutionUiState.Loading ->
                LoadingStateContent(modifier = Modifier.padding(innerPadding))

            is ConflictResolutionUiState.NotFound -> CenteredStatusMessage(
                title = stringResource(R.string.conflict_not_found_title),
                message = stringResource(uiState.messageResId),
                iconResId = R.drawable.ic_check,
                actionLabel = stringResource(R.string.cd_navigate_back),
                onAction = { onEvent(ConflictResolutionUiEvent.NavigateBackClicked) },
                modifier = Modifier.padding(innerPadding),
            )

            is ConflictResolutionUiState.Error -> CenteredStatusMessage(
                title = stringResource(R.string.conflict_screen_title),
                message = stringResource(uiState.messageResId),
                iconResId = R.drawable.ic_warning,
                actionLabel = stringResource(R.string.cd_navigate_back),
                onAction = { onEvent(ConflictResolutionUiEvent.NavigateBackClicked) },
                modifier = Modifier.padding(innerPadding),
            )

            is ConflictResolutionUiState.Content -> {
                ConflictResolutionContent(
                    state = uiState,
                    onEvent = onEvent,
                    onOpenDatePicker = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding(),
                )

                if (showDatePicker) {
                    val initialMillis = uiState.manualDraft.dueDate
                        ?.atStartOfDay(ZoneOffset.UTC)
                        ?.toInstant()
                        ?.toEpochMilli()
                    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
                    DatePickerDialog(
                        onDismissRequest = { showDatePicker = false },
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = DatePickerDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val selectedDate = datePickerState.selectedDateMillis?.let { millis ->
                                        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                                    }
                                    onEvent(ConflictResolutionUiEvent.ManualDueDateChanged(selectedDate))
                                    showDatePicker = false
                                },
                            ) {
                                Text(text = stringResource(R.string.action_confirm))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDatePicker = false }) {
                                Text(text = stringResource(R.string.action_cancel))
                            }
                        },
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConflictResolutionContent(
    state: ConflictResolutionUiState.Content,
    onEvent: (ConflictResolutionUiEvent) -> Unit,
    onOpenDatePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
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
            PostureBanner(posture = state.posture)

            if (state.inlineErrorResId != null) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FieldOpsDimens.SpacingMd),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(state.inlineErrorResId),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onEvent(ConflictResolutionUiEvent.DismissInlineError) },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Text(text = stringResource(R.string.action_dismiss))
                        }
                    }
                }
            }

            VersionContextCard(state = state)

            Text(
                text = stringResource(R.string.conflict_comparison_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            FieldOpsSectionCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingLg),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                ) {
                    state.fieldComparisons.forEachIndexed { index, comparison ->
                        ConflictFieldRow(
                            comparison = comparison,
                            localRevision = state.localRevisionText,
                            remoteRevision = state.remoteRevisionText,
                        )
                        if (index < state.fieldComparisons.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }

            if (state.manualDraft.isEditing) {
                ManualResolutionEditorCard(
                    state = state,
                    onEvent = onEvent,
                    onOpenDatePicker = onOpenDatePicker,
                )
            }

            ResolutionActionsSection(
                state = state,
                onEvent = onEvent,
            )

            FieldOpsSectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingLg),
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sync),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.conflict_offline_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PostureBanner(posture: ConflictDeletionPosture) {
    val (titleRes, messageRes, isWarning) = when (posture) {
        ConflictDeletionPosture.ACTIVE_BOTH -> Triple(
            R.string.conflict_posture_active_title,
            R.string.conflict_posture_active_message,
            false,
        )

        ConflictDeletionPosture.REMOTE_DELETED -> Triple(
            R.string.conflict_posture_remote_deleted_title,
            R.string.conflict_posture_remote_deleted_message,
            true,
        )

        ConflictDeletionPosture.LOCAL_DELETED -> Triple(
            R.string.conflict_posture_local_deleted_title,
            R.string.conflict_posture_local_deleted_message,
            true,
        )

        ConflictDeletionPosture.BOTH_DELETED -> Triple(
            R.string.conflict_posture_both_deleted_title,
            R.string.conflict_posture_both_deleted_message,
            false,
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isWarning) {
            FieldOpsTheme.colors.overdueContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        contentColor = if (isWarning) {
            FieldOpsTheme.colors.onOverdueContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(messageRes),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun VersionContextCard(state: ConflictResolutionUiState.Content) {
    FieldOpsSectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
        ) {
            Text(
                text = stringResource(R.string.conflict_metadata_heading),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            VersionLine(
                title = stringResource(R.string.conflict_local_version_label, state.localRevisionText),
                timestamp = stringResource(R.string.conflict_updated_at_label, state.localUpdatedAtText),
            )
            VersionLine(
                title = stringResource(R.string.conflict_remote_version_label, state.remoteRevisionText),
                timestamp = stringResource(R.string.conflict_updated_at_label, state.remoteUpdatedAtText),
            )
            Text(
                text = stringResource(R.string.conflict_detected_at_label, state.detectedAtText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VersionLine(
    title: String,
    timestamp: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = timestamp,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConflictFieldRow(
    comparison: ConflictFieldDiffUi,
    localRevision: String,
    remoteRevision: String,
) {
    val localText = comparison.localValueResId?.let { stringResource(it) }
        ?: comparison.localValueText
        ?: stringResource(R.string.conflict_empty_value)
    val remoteText = comparison.remoteValueResId?.let { stringResource(it) }
        ?: comparison.remoteValueText
        ?: stringResource(R.string.conflict_empty_value)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(comparison.labelResId),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (comparison.isDifferent) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = FieldOpsTheme.colors.overdueContainer,
                    contentColor = FieldOpsTheme.colors.onOverdueContainer,
                ) {
                    Text(
                        text = stringResource(R.string.conflict_field_changed_badge),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(
                            horizontal = FieldOpsDimens.SpacingSm,
                            vertical = FieldOpsDimens.SpacingXs,
                        ),
                    )
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(FieldOpsDimens.SpacingMd),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            ) {
                Text(
                    text = stringResource(R.string.conflict_local_version_label, localRevision),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = localText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(FieldOpsDimens.SpacingMd),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            ) {
                Text(
                    text = stringResource(R.string.conflict_remote_version_label, remoteRevision),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = remoteText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ManualResolutionEditorCard(
    state: ConflictResolutionUiState.Content,
    onEvent: (ConflictResolutionUiEvent) -> Unit,
    onOpenDatePicker: () -> Unit,
) {
    val draft = state.manualDraft
    val priorityLabels = TaskPriority.entries.map { stringResource(it.labelResId()) }
    val statusLabels = TaskStatus.entries.map { stringResource(it.labelResId()) }

    FieldOpsSectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
        ) {
            Text(
                text = stringResource(R.string.conflict_manual_editor_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            ) {
                OutlinedButton(
                    onClick = { onEvent(ConflictResolutionUiEvent.PopulateManualFromLocal) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_manual_load_local))
                }
                if (state.posture != ConflictDeletionPosture.REMOTE_DELETED) {
                    OutlinedButton(
                        onClick = { onEvent(ConflictResolutionUiEvent.PopulateManualFromRemote) },
                        enabled = !state.isSubmitting,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.conflict_manual_load_remote))
                    }
                }
            }

            OutlinedTextField(
                value = draft.title,
                onValueChange = { onEvent(ConflictResolutionUiEvent.ManualTitleChanged(it)) },
                label = { Text(text = stringResource(R.string.task_form_title_label)) },
                isError = draft.titleErrorResId != null,
                supportingText = draft.titleErrorResId?.let { errorId ->
                    { Text(text = stringResource(errorId)) }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = draft.description,
                onValueChange = { onEvent(ConflictResolutionUiEvent.ManualDescriptionChanged(it)) },
                label = { Text(text = stringResource(R.string.task_detail_description_label)) },
                isError = draft.descriptionErrorResId != null,
                supportingText = draft.descriptionErrorResId?.let { errorId ->
                    { Text(text = stringResource(errorId)) }
                },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.task_detail_priority_label),
                style = MaterialTheme.typography.labelLarge,
            )
            FieldOpsSegmentedSelector(
                options = TaskPriority.entries,
                selectedOption = draft.priority,
                onOptionSelected = { priority ->
                    onEvent(ConflictResolutionUiEvent.ManualPriorityChanged(priority))
                },
                optionLabel = { priority -> priorityLabels[priority.ordinal] },
                enabled = !state.isSubmitting,
            )

            Text(
                text = stringResource(R.string.task_detail_status_label),
                style = MaterialTheme.typography.labelLarge,
            )
            FieldOpsSegmentedSelector(
                options = TaskStatus.entries,
                selectedOption = draft.status,
                onOptionSelected = { status ->
                    onEvent(ConflictResolutionUiEvent.ManualStatusChanged(status))
                },
                optionLabel = { status -> statusLabels[status.ordinal] },
                enabled = !state.isSubmitting,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = draft.dueDate?.let(::formatCalendarDate)
                        ?: stringResource(R.string.conflict_empty_value),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs)) {
                    if (draft.dueDate != null) {
                        TextButton(
                            onClick = { onEvent(ConflictResolutionUiEvent.ManualDueDateChanged(null)) },
                            modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                        ) {
                            Text(text = stringResource(R.string.task_form_clear_due_date))
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenDatePicker,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.task_detail_due_date_label))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
            ) {
                OutlinedButton(
                    onClick = { onEvent(ConflictResolutionUiEvent.CancelManualResolveClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_cancel_manual))
                }
                Button(
                    onClick = {
                        if (state.posture == ConflictDeletionPosture.REMOTE_DELETED) {
                            onEvent(ConflictResolutionUiEvent.SaveAsNewTaskClicked)
                        } else {
                            onEvent(ConflictResolutionUiEvent.SubmitManualResolveClicked)
                        }
                    },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = FieldOpsDimens.SpacingSm)
                                .size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    }
                    Text(
                        text = stringResource(
                            if (state.posture == ConflictDeletionPosture.REMOTE_DELETED) {
                                R.string.conflict_action_save_as_new_task
                            } else {
                                R.string.conflict_action_save_manual
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ResolutionActionsSection(
    state: ConflictResolutionUiState.Content,
    onEvent: (ConflictResolutionUiEvent) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
    ) {
        when (state.posture) {
            ConflictDeletionPosture.ACTIVE_BOTH -> {
                Button(
                    onClick = { onEvent(ConflictResolutionUiEvent.KeepLocalClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_keep_local))
                }
                OutlinedButton(
                    onClick = { onEvent(ConflictResolutionUiEvent.AcceptRemoteClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_accept_remote))
                }
                if (!state.manualDraft.isEditing) {
                    OutlinedButton(
                        onClick = { onEvent(ConflictResolutionUiEvent.StartManualResolveClicked) },
                        enabled = !state.isSubmitting,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.conflict_action_manual_resolve))
                    }
                }
            }

            ConflictDeletionPosture.REMOTE_DELETED -> {
                Button(
                    onClick = { onEvent(ConflictResolutionUiEvent.SaveAsNewTaskClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_save_as_new_task))
                }
                if (!state.manualDraft.isEditing) {
                    OutlinedButton(
                        onClick = { onEvent(ConflictResolutionUiEvent.StartManualResolveClicked) },
                        enabled = !state.isSubmitting,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.conflict_action_manual_resolve))
                    }
                }
                OutlinedButton(
                    onClick = { onEvent(ConflictResolutionUiEvent.AcceptDeletionClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_accept_deletion))
                }
            }

            ConflictDeletionPosture.LOCAL_DELETED -> {
                Button(
                    onClick = { onEvent(ConflictResolutionUiEvent.KeepLocalDeletionClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_keep_local_deletion))
                }
                OutlinedButton(
                    onClick = { onEvent(ConflictResolutionUiEvent.AcceptRemoteClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_accept_remote))
                }
            }

            ConflictDeletionPosture.BOTH_DELETED -> {
                Button(
                    onClick = { onEvent(ConflictResolutionUiEvent.AcceptDeletionClicked) },
                    enabled = !state.isSubmitting,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.conflict_action_accept_deletion))
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Conflict Active - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Conflict Active - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Conflict Active - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 640, name = "Conflict Active - Expanded")
@Composable
private fun ConflictResolutionActivePreview() {
    FieldOpsLiteTheme {
        ConflictResolutionScreen(
            uiState = ConflictResolutionUiState.Content(
                taskId = "t-1",
                posture = ConflictDeletionPosture.ACTIVE_BOTH,
                localRevisionText = "v1",
                remoteRevisionText = "v3",
                localUpdatedAtText = "2026-12-21 09:00",
                remoteUpdatedAtText = "2026-12-21 10:00",
                detectedAtText = "2026-12-21 10:05",
                fieldComparisons = listOf(
                    ConflictFieldDiffUi(
                        field = ConflictField.TITLE,
                        labelResId = R.string.task_form_title_label,
                        localValueText = "Inspect meter A",
                        remoteValueText = "Inspect meter B",
                        isDifferent = true,
                    ),
                    ConflictFieldDiffUi(
                        field = ConflictField.PRIORITY,
                        labelResId = R.string.task_detail_priority_label,
                        localValueResId = R.string.priority_high,
                        remoteValueResId = R.string.priority_medium,
                        isDifferent = true,
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Conflict Remote Deleted - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Conflict Remote Deleted - Dark")
@Composable
private fun ConflictResolutionRemoteDeletedPreview() {
    FieldOpsLiteTheme {
        ConflictResolutionScreen(
            uiState = ConflictResolutionUiState.Content(
                taskId = "t-2",
                posture = ConflictDeletionPosture.REMOTE_DELETED,
                localRevisionText = "v2",
                remoteRevisionText = "v4",
                localUpdatedAtText = "2026-12-21 09:00",
                remoteUpdatedAtText = "2026-12-21 10:00",
                detectedAtText = "2026-12-21 10:05",
                fieldComparisons = listOf(
                    ConflictFieldDiffUi(
                        field = ConflictField.DELETION_STATE,
                        labelResId = R.string.conflict_field_deletion_label,
                        localValueResId = R.string.conflict_state_active,
                        remoteValueResId = R.string.conflict_state_deleted,
                        isDifferent = true,
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}
