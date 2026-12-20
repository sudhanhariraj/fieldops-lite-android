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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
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

/** Stateless Create/Edit task form screen with calendar due date, domain validation, and unsaved-change guard. */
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
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(text = stringResource(titleResId)) },
                navigationIcon = {
                    IconButton(
                        onClick = { onEvent(TaskFormUiEvent.RequestNavigateBack) },
                        modifier = Modifier.defaultMinSize(
                            minWidth = FieldOpsDimens.MinTouchTarget,
                            minHeight = FieldOpsDimens.MinTouchTarget,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_navigate_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> LoadingStateContent(modifier = Modifier.padding(innerPadding))
            uiState.loadErrorResId != null -> CenteredStatusMessage(
                title = stringResource(titleResId),
                message = stringResource(uiState.loadErrorResId),
                actionLabel = stringResource(R.string.action_try_again),
                onAction = { onEvent(TaskFormUiEvent.RetryLoad) },
                modifier = Modifier.padding(innerPadding),
            )
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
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
                        if (uiState.generalErrorResId != null) {
                            Text(
                                text = uiState.generalErrorResId.asString(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        OutlinedTextField(
                            value = uiState.title,
                            onValueChange = { onEvent(TaskFormUiEvent.TitleChanged(it)) },
                            label = { Text(text = stringResource(R.string.task_form_title_label)) },
                            isError = uiState.titleError != null,
                            supportingText = uiState.titleError?.let { error ->
                                { Text(text = error.asString()) }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = uiState.description,
                            onValueChange = { onEvent(TaskFormUiEvent.DescriptionChanged(it)) },
                            label = { Text(text = stringResource(R.string.task_form_description_label)) },
                            isError = uiState.descriptionError != null,
                            supportingText = uiState.descriptionError?.let { error ->
                                { Text(text = error.asString()) }
                            },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
                            Text(
                                text = stringResource(R.string.task_form_priority_label),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
                            ) {
                                TaskPriority.entries.forEach { priority ->
                                    FilterChip(
                                        selected = uiState.priority == priority,
                                        onClick = { onEvent(TaskFormUiEvent.PriorityChanged(priority)) },
                                        label = { Text(text = stringResource(priority.labelResId())) },
                                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
                            Text(
                                text = stringResource(R.string.task_form_status_label),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
                            ) {
                                TaskStatus.entries.forEach { status ->
                                    FilterChip(
                                        selected = uiState.status == status,
                                        onClick = { onEvent(TaskFormUiEvent.StatusChanged(status)) },
                                        label = { Text(text = stringResource(status.labelResId())) },
                                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
                            Text(
                                text = stringResource(R.string.task_form_due_date_label),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = uiState.dueDate?.let(::formatCalendarDate)
                                    ?: stringResource(R.string.task_no_due_date),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                            ) {
                                OutlinedButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_calendar),
                                        contentDescription = null,
                                        modifier = Modifier.size(FieldOpsDimens.IconSm),
                                    )
                                    Spacer(modifier = Modifier.width(FieldOpsDimens.SpacingSm))
                                    Text(text = stringResource(R.string.task_form_choose_due_date))
                                }
                                if (uiState.dueDate != null) {
                                    TextButton(
                                        onClick = { onEvent(TaskFormUiEvent.DueDateChanged(null)) },
                                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                                    ) {
                                        Text(text = stringResource(R.string.task_form_clear_due_date))
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { onEvent(TaskFormUiEvent.SaveClicked) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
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

        if (showDatePicker) {
            val initialMillis = uiState.dueDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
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

@Preview(showBackground = true, name = "Form Create - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Form Create - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Form Create - Large Font")
@Composable
private fun TaskFormCreatePreview() {
    FieldOpsLiteTheme {
        TaskFormScreen(
            uiState = TaskFormUiState(
                mode = TaskFormMode.CREATE,
                title = "Inspect generator",
                description = "Check coolant & oil pressure",
                dueDate = LocalDate.of(2026, 12, 24),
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
