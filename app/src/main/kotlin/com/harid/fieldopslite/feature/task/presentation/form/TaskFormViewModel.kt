package com.harid.fieldopslite.feature.task.presentation.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.usecase.CreateTaskUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.GetTaskByIdUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskUseCase
import com.harid.fieldopslite.feature.task.presentation.mapper.toUiText
import com.harid.fieldopslite.navigation.TaskFormKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Entry-scoped ViewModel for creating or editing a task (`US2`, `FR-003`, `FR-006`, `FR-010`).
 * All field validation and persistence go strictly through Feature 002's domain use cases.
 */
@HiltViewModel(assistedFactory = TaskFormViewModel.Factory::class)
class TaskFormViewModel
@AssistedInject
constructor(
    @Assisted private val navKey: TaskFormKey,
    private val getActiveOwnerScope: GetActiveOwnerScopeUseCase,
    private val getTaskById: GetTaskByIdUseCase,
    private val createTask: CreateTaskUseCase,
    private val updateTask: UpdateTaskUseCase,
    timeProvider: TimeProvider,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(navKey: TaskFormKey): TaskFormViewModel
    }

    private data class FormSnapshot(
        val title: String = "",
        val description: String = "",
        val priority: TaskPriority = TaskPriority.MEDIUM,
        val status: TaskStatus = TaskStatus.TODO,
        val dueDate: LocalDate? = null,
    )

    private val mode: TaskFormMode = navKey.taskId?.let { TaskFormMode.EDIT(it) } ?: TaskFormMode.CREATE
    private var initialSnapshot = FormSnapshot()
    private val referenceDate: LocalDate = timeProvider.now().atZone(ZoneId.systemDefault()).toLocalDate()

    private val _uiState = MutableStateFlow(
        TaskFormUiState(
            mode = mode,
            isLoading = mode is TaskFormMode.EDIT,
            referenceDate = referenceDate,
        ),
    )
    val uiState: StateFlow<TaskFormUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<TaskFormEffect>(Channel.BUFFERED)
    val effects: Flow<TaskFormEffect> = effectChannel.receiveAsFlow()

    init {
        if (mode is TaskFormMode.EDIT) {
            loadExistingTask(mode.taskId)
        }
    }

    fun onEvent(event: TaskFormUiEvent) {
        when (event) {
            is TaskFormUiEvent.TitleChanged -> updateDraft {
                it.copy(title = event.title, titleError = null, generalErrorResId = null)
            }
            is TaskFormUiEvent.DescriptionChanged -> updateDraft {
                it.copy(description = event.description, descriptionError = null, generalErrorResId = null)
            }
            is TaskFormUiEvent.PriorityChanged -> updateDraft {
                it.copy(priority = event.priority, generalErrorResId = null)
            }
            is TaskFormUiEvent.StatusChanged -> updateDraft {
                it.copy(status = event.status, generalErrorResId = null)
            }
            is TaskFormUiEvent.DueDateChanged -> updateDraft {
                it.copy(dueDate = event.dueDate, generalErrorResId = null)
            }
            TaskFormUiEvent.SaveClicked -> saveTask()
            TaskFormUiEvent.RequestNavigateBack -> handleBackRequest()
            TaskFormUiEvent.DismissDiscardDialog ->
                _uiState.update { it.copy(showDiscardDialog = false) }
            TaskFormUiEvent.ConfirmDiscardAndNavigateBack -> {
                _uiState.update { it.copy(showDiscardDialog = false) }
                effectChannel.trySend(TaskFormEffect.NavigateBack)
            }
            TaskFormUiEvent.RetryLoad -> {
                if (mode is TaskFormMode.EDIT) {
                    loadExistingTask(mode.taskId)
                }
            }
        }
    }

    private fun loadExistingTask(taskId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadErrorResId = null) }
            when (val outcome = getTaskById(getActiveOwnerScope.current(), taskId)) {
                is AppOutcome.Success -> {
                    val task = outcome.value
                    initialSnapshot = FormSnapshot(
                        title = task.title,
                        description = task.description,
                        priority = task.priority,
                        status = task.status,
                        dueDate = task.dueDate,
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadErrorResId = null,
                            title = task.title,
                            description = task.description,
                            priority = task.priority,
                            status = task.status,
                            dueDate = task.dueDate,
                            hasUnsavedChanges = false,
                        )
                    }
                }
                is AppOutcome.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadErrorResId = R.string.task_form_load_error,
                        )
                    }
                }
            }
        }
    }

    private fun updateDraft(transform: (TaskFormUiState) -> TaskFormUiState) {
        _uiState.update { current ->
            val updated = transform(current)
            val currentSnapshot = FormSnapshot(
                title = updated.title,
                description = updated.description,
                priority = updated.priority,
                status = updated.status,
                dueDate = updated.dueDate,
            )
            updated.copy(hasUnsavedChanges = currentSnapshot != initialSnapshot)
        }
    }

    private fun handleBackRequest() {
        if (_uiState.value.hasUnsavedChanges) {
            _uiState.update { it.copy(showDiscardDialog = true) }
        } else {
            effectChannel.trySend(TaskFormEffect.NavigateBack)
        }
    }

    private fun saveTask() {
        val current = _uiState.value
        if (current.isSaving || current.isLoading) return

        val draft = TaskDraft(
            title = current.title,
            description = current.description,
            priority = current.priority,
            status = current.status,
            dueDate = current.dueDate,
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    titleError = null,
                    descriptionError = null,
                    generalErrorResId = null,
                )
            }
            val ownerScope = getActiveOwnerScope.current()
            val outcome = when (mode) {
                TaskFormMode.CREATE -> createTask(ownerScope, draft)
                is TaskFormMode.EDIT -> updateTask(ownerScope, mode.taskId, draft)
            }
            when (outcome) {
                is AppOutcome.Success -> {
                    _uiState.update { it.copy(isSaving = false, hasUnsavedChanges = false) }
                    effectChannel.trySend(TaskFormEffect.SavedAndNavigateBack(outcome.value.id))
                }
                is AppOutcome.Failure -> applyFailure(outcome.error)
            }
        }
    }

    private fun applyFailure(error: TaskError) {
        val mapped = error.toUiText()
        _uiState.update { state ->
            when (error) {
                TaskError.Validation.BlankTitle,
                is TaskError.Validation.TitleTooLong,
                -> state.copy(isSaving = false, titleError = mapped)
                is TaskError.Validation.DescriptionTooLong ->
                    state.copy(isSaving = false, descriptionError = mapped)
                else -> state.copy(isSaving = false, generalErrorResId = mapped)
            }
        }
    }
}
