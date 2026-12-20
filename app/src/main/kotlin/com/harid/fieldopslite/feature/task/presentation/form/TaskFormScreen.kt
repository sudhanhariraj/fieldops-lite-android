package com.harid.fieldopslite.feature.task.presentation.form

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSegmentedSelector
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import com.harid.fieldopslite.feature.task.presentation.mapper.asString
import com.harid.fieldopslite.feature.task.presentation.mapper.formatCalendarDate
import com.harid.fieldopslite.feature.task.presentation.mapper.labelResId
import com.harid.fieldopslite.navigation.TaskFormKey
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Stateful Navigation 3 route for creating or editing a task. */
@Composable
fun TaskFormRoute(
    navKey: TaskFormKey,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskFormViewModel =
        hiltViewModel<TaskFormViewModel, TaskFormViewModel.Factory>(
            creationCallback = { factory -> factory.create(navKey) },
        ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, onNavigateBack) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TaskFormEffect.SavedAndNavigateBack,
                TaskFormEffect.NavigateBack,
                -> onNavigateBack()
            }
        }
    }

    TaskFormScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

/**
 * Stateless Create/Edit task form screen with soft borderless tonal inputs directly on the canvas,
 * 1-tap quick due-date chips, connected Priority/Status selectors, and sticky bottom CTA (`US3`, `FR-005`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskFormScreen(
    uiState: TaskFormUiState,
    onEvent: (TaskFormUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = uiState.hasUnsavedChanges) {
        onEvent(TaskFormUiEvent.RequestNavigateBack)
    }

    val titleResId = when (uiState.mode) {
        TaskFormMode.CREATE -> R.string.task_form_create_title
        is TaskFormMode.EDIT -> R.string.task_form_edit_title
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(titleResId),
                onNavigateBack = { onEvent(TaskFormUiEvent.RequestNavigateBack) },
                centered = true,
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> LoadingStateContent(modifier = Modifier.padding(innerPadding))
            uiState.loadErrorResId != null -> CenteredStatusMessage(
                title = stringResource(titleResId),
                message = stringResource(uiState.loadErrorResId),
                iconResId = R.drawable.ic_warning,
                actionLabel = stringResource(R.string.action_try_again),
                onAction = { onEvent(TaskFormUiEvent.RetryLoad) },
                modifier = Modifier.padding(innerPadding),
            )
            else -> TaskFormBody(
                uiState = uiState,
                onEvent = onEvent,
                onOpenDatePicker = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
            )
        }

        if (showDatePicker) {
            val initialMillis = uiState.dueDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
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
                            val selectedLocalDate = datePickerState.selectedDateMillis?.let { millis ->
                                Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            }
                            onEvent(TaskFormUiEvent.DueDateChanged(selectedLocalDate))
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

        if (uiState.showDiscardDialog) {
            AlertDialog(
                onDismissRequest = { onEvent(TaskFormUiEvent.DismissDiscardDialog) },
                shape = MaterialTheme.shapes.extraLarge,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                title = { Text(text = stringResource(R.string.task_form_discard_title)) },
                text = { Text(text = stringResource(R.string.task_form_discard_message)) },
                confirmButton = {
                    TextButton(
                        onClick = { onEvent(TaskFormUiEvent.ConfirmDiscardAndNavigateBack) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text(text = stringResource(R.string.task_form_discard))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(TaskFormUiEvent.DismissDiscardDialog) }) {
                        Text(text = stringResource(R.string.task_form_keep_editing))
                    }
                },
            )
        }
    }
}

@Composable
private fun TaskFormBody(
    uiState: TaskFormUiState,
    onEvent: (TaskFormUiEvent) -> Unit,
    onOpenDatePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inputColors = TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
    )
    val scrollState = rememberScrollState()
    val priorityLabels = TaskPriority.entries.map { stringResource(it.labelResId()) }
    val statusLabels = TaskStatus.entries.map { stringResource(it.labelResId()) }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(FieldOpsDimens.SpacingLg),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = FieldOpsDimens.MaxContentWidth),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
            ) {
                if (uiState.generalErrorResId != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ) {
                        Text(
                            text = uiState.generalErrorResId.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(FieldOpsDimens.SpacingMd),
                        )
                    }
                }

                TextField(
                    value = uiState.title,
                    onValueChange = { onEvent(TaskFormUiEvent.TitleChanged(it)) },
                    label = { Text(text = stringResource(R.string.task_form_title_label)) },
                    placeholder = { Text(text = stringResource(R.string.task_form_title_placeholder)) },
                    isError = uiState.titleError != null,
                    supportingText = uiState.titleError?.let { error ->
                        { Text(text = error.asString()) }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                TextField(
                    value = uiState.description,
                    onValueChange = { onEvent(TaskFormUiEvent.DescriptionChanged(it)) },
                    label = { Text(text = stringResource(R.string.task_form_description_label)) },
                    placeholder = { Text(text = stringResource(R.string.task_form_description_placeholder)) },
                    isError = uiState.descriptionError != null,
                    supportingText = uiState.descriptionError?.let { error ->
                        { Text(text = error.asString()) }
                    },
                    minLines = 3,
                    maxLines = 6,
                    shape = MaterialTheme.shapes.large,
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
                    Text(
                        text = stringResource(R.string.task_form_priority_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FieldOpsSegmentedSelector(
                        options = TaskPriority.entries,
                        selectedOption = uiState.priority,
                        onOptionSelected = { onEvent(TaskFormUiEvent.PriorityChanged(it)) },
                        optionLabel = { priority -> priorityLabels[priority.ordinal] },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
                    Text(
                        text = stringResource(R.string.task_form_status_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FieldOpsSegmentedSelector(
                        options = TaskStatus.entries,
                        selectedOption = uiState.status,
                        onOptionSelected = { onEvent(TaskFormUiEvent.StatusChanged(it)) },
                        optionLabel = { status -> statusLabels[status.ordinal] },
                    )
                }

                QuickDueDateSection(
                    dueDate = uiState.dueDate,
                    referenceDate = uiState.referenceDate,
                    onSelectDate = { onEvent(TaskFormUiEvent.DueDateChanged(it)) },
                    onPickDate = onOpenDatePicker,
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = FieldOpsDimens.SpacingLg,
                        vertical = FieldOpsDimens.SpacingMd,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = { onEvent(TaskFormUiEvent.SaveClicked) },
                    enabled = !uiState.isSaving,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = FieldOpsDimens.MaxContentWidth)
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.isSaving) R.string.task_form_saving else R.string.task_form_save,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickDueDateSection(
    dueDate: LocalDate?,
    referenceDate: LocalDate,
    onSelectDate: (LocalDate?) -> Unit,
    onPickDate: () -> Unit,
) {
    val todayDate = referenceDate
    val tomorrowDate = referenceDate.plusDays(1)
    val nextWeekDate = referenceDate.plusDays(7)
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

    Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.task_form_due_date_label),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = dueDate?.let(::formatCalendarDate)
                    ?: stringResource(R.string.task_no_due_date),
                style = MaterialTheme.typography.bodyMedium,
                color = if (dueDate != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
        ) {
            FilterChip(
                selected = dueDate == todayDate,
                onClick = { onSelectDate(todayDate) },
                label = { Text(text = stringResource(R.string.task_form_due_today)) },
                colors = chipColors,
                border = null,
                modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            )
            FilterChip(
                selected = dueDate == tomorrowDate,
                onClick = { onSelectDate(tomorrowDate) },
                label = { Text(text = stringResource(R.string.task_form_due_tomorrow)) },
                colors = chipColors,
                border = null,
                modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            )
            FilterChip(
                selected = dueDate == nextWeekDate,
                onClick = { onSelectDate(nextWeekDate) },
                label = { Text(text = stringResource(R.string.task_form_due_next_week)) },
                colors = chipColors,
                border = null,
                modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            )
            AssistChip(
                onClick = onPickDate,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = null,
                        modifier = Modifier.size(FieldOpsDimens.IconSm),
                    )
                },
                label = { Text(text = stringResource(R.string.task_form_pick_date)) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    leadingIconContentColor = MaterialTheme.colorScheme.primary,
                ),
                border = null,
                modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            )
            if (dueDate != null) {
                TextButton(
                    onClick = { onSelectDate(null) },
                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = null,
                        modifier = Modifier.size(FieldOpsDimens.IconSm),
                    )
                    Spacer(modifier = Modifier.width(FieldOpsDimens.SpacingXs))
                    Text(text = stringResource(R.string.task_form_clear_due_date))
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Form Create - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Form Create - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Form Create - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "Form Create - Expanded")
@Composable
private fun TaskFormCreatePreview() {
    FieldOpsLiteTheme {
        TaskFormScreen(
            uiState = TaskFormUiState(
                mode = TaskFormMode.CREATE,
                title = "Inspect generator",
                description = "Check coolant & oil pressure",
                dueDate = LocalDate.of(2026, 12, 24),
                referenceDate = LocalDate.of(2026, 12, 20),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Form Validation Error - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Form Validation Error - Dark")
@Composable
private fun TaskFormErrorPreview() {
    FieldOpsLiteTheme {
        TaskFormScreen(
            uiState = TaskFormUiState(
                mode = TaskFormMode.CREATE,
                titleError = UiText.Resource(R.string.error_blank_title),
                referenceDate = LocalDate.of(2026, 12, 20),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Form Loading - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Form Loading - Dark")
@Composable
private fun TaskFormLoadingPreview() {
    FieldOpsLiteTheme {
        TaskFormScreen(
            uiState = TaskFormUiState(mode = TaskFormMode.EDIT("1"), isLoading = true),
            onEvent = {},
        )
    }
}
